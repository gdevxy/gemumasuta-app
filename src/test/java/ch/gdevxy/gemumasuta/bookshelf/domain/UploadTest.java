package ch.gdevxy.gemumasuta.bookshelf.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import ch.gdevxy.gemumasuta.bookshelf.BookKind;
import ch.gdevxy.gemumasuta.ruleset.GameKeys;
import ch.gdevxy.gemumasuta.shared.GmId;
import ch.gdevxy.gemumasuta.shared.InvalidInputException;
import java.util.UUID;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

class UploadTest {

	private static final long PIECE = Pieces.PIECE_SIZE;

	@Test
	void a_file_nobody_has_is_wanted_as_a_whole() {
		assertThat(upload(3 * PIECE + 1, null).wanted()).containsExactly(0, 1, 2, 3);
	}

	@Test
	void a_known_file_is_proven_with_a_few_pieces_from_anywhere() {
		var upload = upload(30 * PIECE, UUID.randomUUID());

		assertThat(upload.wanted()).hasSize(3).isSorted().allMatch(piece -> piece < 30);
	}

	@Test
	void the_same_game_master_proves_a_file_with_the_same_pieces_each_time() {
		var gm = new GmId(UUID.randomUUID());
		var known = UUID.randomUUID();

		assertThat(upload(gm, 30 * PIECE, known).wanted()).isEqualTo(upload(gm, 30 * PIECE, known).wanted());
	}

	@Test
	void other_game_masters_and_other_files_have_pieces_of_their_own() {
		var gm = new GmId(UUID.randomUUID());
		var known = UUID.randomUUID();

		assertThat(Stream.generate(() -> upload(30 * PIECE, known).wanted()).limit(20).distinct()).hasSizeGreaterThan(1);
		assertThat(Stream.generate(() -> upload(gm, 30 * PIECE, UUID.randomUUID()).wanted()).limit(20).distinct()).hasSizeGreaterThan(1);
	}

	@Test
	void the_last_piece_is_shorter() {
		var pieces = new Pieces(PIECE + 5);

		assertThat(pieces.count()).isEqualTo(2);
		assertThat(pieces.length(0)).isEqualTo((int) PIECE);
		assertThat(pieces.length(1)).isEqualTo(5);
		assertThatExceptionOfType(InvalidInputException.class).isThrownBy(() -> pieces.length(2));
	}

	@Test
	void a_book_has_300_mb_at_most() {
		assertThat(new Pieces(300L * 1024 * 1024).count()).isEqualTo(38);
		assertThatExceptionOfType(InvalidInputException.class).isThrownBy(() -> new Pieces(300L * 1024 * 1024 + 1)).withMessageContaining("300 MB");
		assertThatExceptionOfType(InvalidInputException.class).isThrownBy(() -> new Pieces(0));
	}

	private static Upload upload(long size, UUID known) {
		return upload(new GmId(UUID.randomUUID()), size, known);
	}

	private static Upload upload(GmId gm, long size, UUID known) {
		return Upload.begin(gm, new BookWords(GameKeys.FIFTH_EDITION, "Kettles", BookKind.RULES, null), new Pieces(size), new Fingerprint("a".repeat(64)), known);
	}
}
