package ch.gdevxy.gemumasuta.identity.adapter.out.pictures;

import ch.gdevxy.gemumasuta.identity.domain.ProviderPictures;
import ch.gdevxy.gemumasuta.shared.imaging.SmallSquares;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpClient.Redirect;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse.BodyHandlers;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.function.Predicate;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

@Component
@Slf4j
class HttpProviderPictures implements ProviderPictures {

	static final int LARGEST = 2 * 1024 * 1024;

	private static final List<String> HOSTS = List.of(".googleusercontent.com", ".githubusercontent.com", "cdn.discordapp.com");
	/** Whoever signs in waits for it. */
	private static final Duration PATIENCE = Duration.ofSeconds(3);

	private final HttpClient http = HttpClient.newBuilder().followRedirects(Redirect.NEVER).build();
	private final Predicate<URI> trusted;
	private final Duration patience;

	@Autowired
	HttpProviderPictures() {
		this(HttpProviderPictures::isOfProvider, PATIENCE);
	}

	HttpProviderPictures(Predicate<URI> trusted, Duration patience) {
		this.trusted = trusted;
		this.patience = patience;
	}

	static boolean isOfProvider(URI address) {
		var host = address.getHost();
		return "https".equals(address.getScheme()) && address.getPort() == -1 && host != null && HOSTS.stream().anyMatch(host::endsWith);
	}

	@Override
	public Optional<byte[]> read(URI address) {
		if (!trusted.test(address)) {
			log.warn("No picture is taken from {}", address.getHost());
			return Optional.empty();
		}
		var reading = http.sendAsync(HttpRequest.newBuilder(address).build(), BodyHandlers.limiting(BodyHandlers.ofByteArray(), LARGEST));
		try {
			var answer = reading.get(patience.toMillis(), TimeUnit.MILLISECONDS);
			if (answer.statusCode() != 200) {
				throw new IOException("It was answered with " + answer.statusCode());
			}
			return Optional.of(SmallSquares.of(answer.body()));
		} catch (ExecutionException | TimeoutException | IOException | IllegalArgumentException e) {
			log.warn("The picture at {} cannot be used: {}", address.getHost(), e.toString());
			return Optional.empty();
		} catch (InterruptedException _) {
			Thread.currentThread().interrupt();
			return Optional.empty();
		} finally {
			reading.cancel(true);
		}
	}
}
