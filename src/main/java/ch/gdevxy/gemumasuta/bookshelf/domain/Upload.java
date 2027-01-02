package ch.gdevxy.gemumasuta.bookshelf.domain;

import ch.gdevxy.gemumasuta.shared.GmId;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * A book on its way.
 *
 * @param file the id it will be stored under
 * @param knownFile a stored file that seems to be the same, or null
 * @param askedFor the pieces that prove it, none when no file is known
 * @param handle of the storage for the pieces that arrived, or null before the first
 * @param stored pieces that arrived
 * @param proven pieces that are the same in the known file
 */
public record Upload(UUID id, GmId gm, BookWords words, Pieces pieces, Fingerprint fingerprint, UUID file, UUID knownFile, List<Integer> askedFor,
		String handle, Set<Integer> stored, Set<Integer> proven, Instant since) {

	private static final int PROOFS = 3;

	public static Upload begin(GmId gm, BookWords words, Pieces pieces, Fingerprint fingerprint, UUID knownFile) {
		return new Upload(UUID.randomUUID(), gm, words, pieces, fingerprint, UUID.randomUUID(), knownFile,
				knownFile == null ? List.of() : proofs(gm, knownFile, pieces), null, Set.of(), Set.of(), Instant.now());
	}

	/** The same each time, so that beginning again is no way to be asked for other pieces. Nobody can work them out, because the id of a stored file is never told. */
	private static List<Integer> proofs(GmId gm, UUID knownFile, Pieces pieces) {
		return pieces.all().stream().sorted(Comparator.comparing(piece -> lot(gm, knownFile, piece))).limit(PROOFS).sorted().toList();
	}

	private static String lot(GmId gm, UUID knownFile, int piece) {
		try {
			var drawn = "%s/%s/%d".formatted(knownFile, gm.value(), piece).getBytes(StandardCharsets.UTF_8);
			return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(drawn));
		} catch (NoSuchAlgorithmException e) {
			throw new IllegalStateException(e);
		}
	}

	public boolean isKnown() {
		return knownFile != null;
	}

	public List<Integer> wanted() {
		return isKnown()
				? askedFor.stream().filter(piece -> !proven.contains(piece)).toList()
				: pieces.all().stream().filter(piece -> !stored.contains(piece)).toList();
	}
}
