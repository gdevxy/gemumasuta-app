package ch.gdevxy.gemumasuta.identity.domain;

import ch.gdevxy.gemumasuta.shared.GmId;
import java.util.Optional;
import java.util.UUID;

/** At most one for each account, brought by the game master. It goes with the account. */
public interface OwnPictures {

	/** In place of the one from before, and shown from now on. */
	void keep(GmId gm, byte[] picture);

	void drop(GmId gm);

	Optional<byte[]> find(GmId gm, UUID id);
}
