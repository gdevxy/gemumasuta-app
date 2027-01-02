package ch.gdevxy.gemumasuta.identity.adapter.out.persistence;

import ch.gdevxy.gemumasuta.identity.domain.OwnPictures;
import ch.gdevxy.gemumasuta.shared.GmId;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
class JdbcOwnPictures implements OwnPictures {

	private final JdbcClient jdbc;

	@Override
	public void keep(GmId gm, byte[] picture) {
		jdbc.sql("""
				INSERT INTO identity.own_picture (account_id, id, content, shown) VALUES (:gm, :id, :content, TRUE)
				ON CONFLICT (account_id) DO UPDATE SET id = excluded.id, content = excluded.content, shown = TRUE
				""")
				.param("gm", gm.value())
				.param("id", UUID.randomUUID())
				.param("content", picture)
				.update();
	}

	@Override
	public void drop(GmId gm) {
		jdbc.sql("DELETE FROM identity.own_picture WHERE account_id = :gm").param("gm", gm.value()).update();
	}

	@Override
	public Optional<byte[]> find(GmId gm, UUID id) {
		return jdbc.sql("SELECT content FROM identity.own_picture WHERE id = :id AND account_id = :gm")
				.param("id", id)
				.param("gm", gm.value())
				.query((row, _) -> row.getBytes("content"))
				.optional();
	}
}
