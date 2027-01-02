package ch.gdevxy.gemumasuta.identity.application;

import ch.gdevxy.gemumasuta.identity.domain.Account;
import ch.gdevxy.gemumasuta.identity.domain.Accounts;
import ch.gdevxy.gemumasuta.identity.domain.OwnPictures;
import ch.gdevxy.gemumasuta.identity.domain.SignInPictures;
import ch.gdevxy.gemumasuta.shared.GmId;
import ch.gdevxy.gemumasuta.shared.InvalidInputException;
import ch.gdevxy.gemumasuta.shared.NotFoundException;
import ch.gdevxy.gemumasuta.shared.imaging.SmallSquares;
import java.io.IOException;
import java.util.UUID;
import java.util.concurrent.locks.Lock;
import java.util.concurrent.locks.ReentrantLock;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionOperations;

/** The pictures game masters can be shown with, and the one they bring themselves. */
@Service
@RequiredArgsConstructor
public class Likeness {

	public static final int LARGEST = 2 * 1024 * 1024;

	private final Accounts accounts;
	private final OwnPictures own;
	private final SignInPictures fromSignIns;
	private final TransactionOperations transaction;
	/** An open picture takes a lot of memory. */
	private final Lock drawing = new ReentrantLock();

	/** Draws before the transaction begins, so that no connection waits for it. */
	public Account bring(GmId gm, byte[] content) {
		if (content.length > LARGEST) {
			throw new InvalidInputException("This picture is too large. Use one of at most 2 MB.");
		}
		var picture = draw(content);
		return change(gm, () -> {
			accounts.showInitials(gm);
			own.keep(gm, picture);
		});
	}

	public Account remove(GmId gm) {
		return change(gm, () -> own.drop(gm));
	}

	public byte[] show(GmId gm, UUID id) {
		return own.find(gm, id).or(() -> fromSignIns.find(gm, id)).orElseThrow(() -> new NotFoundException("Picture"));
	}

	private Account change(GmId gm, Runnable change) {
		return transaction.execute(_ -> {
			if (!accounts.lock(gm)) {
				throw new NotFoundException("Account");
			}
			change.run();
			return accounts.find(gm).orElseThrow(() -> new NotFoundException("Account"));
		});
	}

	private byte[] draw(byte[] content) {
		drawing.lock();
		try {
			return SmallSquares.of(content);
		} catch (IOException | IllegalArgumentException _) {
			throw new InvalidInputException("This picture cannot be opened. Use a JPEG or a PNG.");
		} finally {
			drawing.unlock();
		}
	}
}
