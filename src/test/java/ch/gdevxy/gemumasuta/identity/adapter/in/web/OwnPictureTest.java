package ch.gdevxy.gemumasuta.identity.adapter.in.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ch.gdevxy.gemumasuta.identity.IdentityTest;
import ch.gdevxy.gemumasuta.identity.application.SignIn;
import ch.gdevxy.gemumasuta.identity.domain.Account;
import ch.gdevxy.gemumasuta.identity.domain.ExternalIdentity;
import ch.gdevxy.gemumasuta.identity.domain.SignInPictures;
import ch.gdevxy.gemumasuta.shared.GmId;
import com.jayway.jsonpath.JsonPath;
import jakarta.servlet.http.Cookie;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.UUID;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

@IdentityTest
class OwnPictureTest {

	@Autowired
	MockMvc http;
	@Autowired
	JdbcClient jdbc;
	@Autowired
	SignIn signIn;
	@Autowired
	SignInPictures pictures;

	private ExternalIdentity github;
	private GmId nova;

	@BeforeEach
	void nova_is_here() {
		github = new ExternalIdentity("github", UUID.randomUUID().toString());
		nova = signIn.with(github, new Account.Profile("Nova", null)).id();
	}

	@Test
	void a_picture_that_is_brought_is_shown_at_once() throws Exception {
		me(nova).andExpect(jsonPath("$.ownPicture").isEmpty());

		var id = bring(nova, picture(900, 900));

		me(nova).andExpect(jsonPath("$.ownPicture").value(id)).andExpect(jsonPath("$.picture.provider").value("own")).andExpect(jsonPath("$.picture.id").value(id));
		var shown = show(nova, id).andExpect(status().isOk()).andExpect(content().contentType(MediaType.IMAGE_JPEG))
				.andExpect(header().string("Cache-Control", containsString("private"))).andExpect(header().string("X-Content-Type-Options", "nosniff"))
				.andReturn().getResponse().getContentAsByteArray();
		assertThat(ImageIO.read(new ByteArrayInputStream(shown)).getWidth()).isEqualTo(384);
	}

	@Test
	void it_stays_while_something_else_is_shown() throws Exception {
		pictures.keep(github, picture(8, 8));
		var id = bring(nova, picture(40, 40));

		change(nova, "github").andExpect(jsonPath("$.picture.provider").value("github")).andExpect(jsonPath("$.ownPicture").value(id));
		change(nova, "own").andExpect(jsonPath("$.picture.id").value(id));
		change(nova, "").andExpect(jsonPath("$.picture").isEmpty()).andExpect(jsonPath("$.ownPicture").value(id));
		change(nova, "own").andExpect(jsonPath("$.picture.id").value(id));
	}

	@Test
	void removing_it_brings_the_initials_back() throws Exception {
		pictures.keep(github, picture(8, 8));
		change(nova, "github");
		var id = bring(nova, picture(40, 40));

		remove(nova).andExpect(status().isOk()).andExpect(jsonPath("$.picture").isEmpty()).andExpect(jsonPath("$.ownPicture").isEmpty());

		show(nova, id).andExpect(status().isNotFound());
		change(nova, "own").andExpect(status().isUnprocessableContent());
		remove(nova).andExpect(status().isOk());
	}

	@Test
	void removing_it_leaves_what_is_shown_instead() throws Exception {
		pictures.keep(github, picture(8, 8));
		bring(nova, picture(40, 40));
		change(nova, "github");

		remove(nova).andExpect(jsonPath("$.picture.provider").value("github"));
	}

	@Test
	void another_one_takes_its_place() throws Exception {
		var before = bring(nova, picture(40, 40));
		change(nova, "");

		var now = bring(nova, picture(60, 60));

		me(nova).andExpect(jsonPath("$.picture.id").value(now));
		show(nova, before).andExpect(status().isNotFound());
		assertThat(stored(nova)).isOne();
	}

	@Test
	void what_is_no_picture_or_too_large_changes_nothing() throws Exception {
		var id = bring(nova, picture(40, 40));

		send(nova, "no picture".getBytes()).andExpect(status().isUnprocessableContent()).andExpect(jsonPath("$.detail", containsString("cannot be opened")));
		send(nova, new byte[2 * 1024 * 1024 + 1]).andExpect(status().isUnprocessableContent()).andExpect(jsonPath("$.detail", containsString("too large")));

		me(nova).andExpect(jsonPath("$.picture.id").value(id));
	}

	@Test
	void nobody_sees_or_changes_the_picture_of_somebody_else() throws Exception {
		var id = bring(nova, picture(40, 40));
		var kestrel = signIn.with(new ExternalIdentity("github", UUID.randomUUID().toString()), new Account.Profile("Kestrel", null)).id();

		show(kestrel, id).andExpect(status().isNotFound());
		http.perform(get("/api/me/pictures/" + id)).andExpect(status().isUnauthorized());
		change(kestrel, "own").andExpect(status().isUnprocessableContent());
		var theirs = bring(kestrel, picture(20, 20));
		remove(kestrel);

		assertThat(theirs).isNotEqualTo(id);
		me(nova).andExpect(jsonPath("$.picture.id").value(id));
		show(nova, id).andExpect(status().isOk());
	}

	@Test
	void nobody_brings_one_without_being_signed_in() throws Exception {
		http.perform(written(put("/api/me/picture")).contentType(MediaType.IMAGE_JPEG).content(picture(8, 8))).andExpect(status().isUnauthorized());
		http.perform(written(delete("/api/me/picture"))).andExpect(status().isUnauthorized());
	}

	@Test
	void a_deleted_account_leaves_no_picture() throws Exception {
		bring(nova, picture(40, 40));

		http.perform(by(nova, delete("/api/me"))).andExpect(status().isNoContent());

		assertThat(stored(nova)).isZero();
		send(nova, picture(40, 40)).andExpect(status().is(not(200)));
		assertThat(stored(nova)).isZero();
	}

	private int stored(GmId who) {
		return jdbc.sql("SELECT count(*) FROM identity.own_picture WHERE account_id = :id").param("id", who.value()).query(Integer.class).single();
	}

	private String bring(GmId who, byte[] picture) throws Exception {
		return JsonPath.read(send(who, picture).andExpect(status().isOk()).andReturn().getResponse().getContentAsString(), "$.ownPicture");
	}

	private ResultActions send(GmId who, byte[] picture) throws Exception {
		return http.perform(by(who, put("/api/me/picture")).contentType(MediaType.IMAGE_JPEG).content(picture));
	}

	private ResultActions remove(GmId who) throws Exception {
		return http.perform(by(who, delete("/api/me/picture")));
	}

	private ResultActions show(GmId who, String id) throws Exception {
		return http.perform(by(who, get("/api/me/pictures/" + id)));
	}

	private ResultActions me(GmId who) throws Exception {
		return http.perform(by(who, get("/api/me"))).andExpect(status().isOk());
	}

	private ResultActions change(GmId who, String picture) throws Exception {
		return http.perform(by(who, put("/api/me")).contentType(MediaType.APPLICATION_JSON).content("{\"name\": \"Nova\", \"picture\": \"%s\"}".formatted(picture)));
	}

	private static MockHttpServletRequestBuilder by(GmId who, MockHttpServletRequestBuilder request) {
		return written(request).with(user(who.value().toString()));
	}

	/** As a browser does it, because what Spring offers for tests changes the application for every test after it. */
	private static MockHttpServletRequestBuilder written(MockHttpServletRequestBuilder request) {
		return request.cookie(new Cookie("XSRF-TOKEN", "token")).header("X-XSRF-TOKEN", "token");
	}

	private static byte[] picture(int width, int height) throws IOException {
		var content = new ByteArrayOutputStream();
		ImageIO.write(new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB), "jpg", content);
		return content.toByteArray();
	}
}
