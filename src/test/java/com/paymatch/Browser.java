package com.paymatch;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.CookieManager;
import java.net.CookiePolicy;
import java.net.HttpCookie;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpRequest.BodyPublisher;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;
import java.nio.charset.StandardCharsets;
import java.util.Map;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Sends real HTTP requests, keeping cookies and copying the CSRF cookie into a header as the website does. */
class Browser {

	private static final JsonMapper JSON = JsonMapper.shared();

	private final CookieManager cookies = new CookieManager(null, CookiePolicy.ACCEPT_ALL);

	private final HttpClient http = HttpClient.newBuilder().cookieHandler(cookies).build();

	private final String address;

	Browser(int port) {
		this.address = "http://127.0.0.1:" + port;
	}

	record Reply(int status, JsonNode body, HttpResponse<String> raw) {

		String code() {
			return body.path("code").asString();
		}

	}

	Reply get(String path) {
		return send(HttpRequest.newBuilder(URI.create(address + path)).GET());
	}

	Reply post(String path) {
		return post(path, Map.of());
	}

	Reply post(String path, Object body) {
		return postRaw(path, "application/json", BodyPublishers.ofString(JSON.writeValueAsString(body)));
	}

	Reply upload(String path, String filename, byte[] content) {
		ByteArrayOutputStream form = new ByteArrayOutputStream();
		form.writeBytes(("--boundary\r\nContent-Disposition: form-data; name=\"file\"; filename=\"" + filename
				+ "\"\r\nContent-Type: text/csv\r\n\r\n")
			.getBytes(StandardCharsets.UTF_8));
		form.writeBytes(content);
		form.writeBytes("\r\n--boundary--\r\n".getBytes(StandardCharsets.UTF_8));
		return postRaw(path, "multipart/form-data; boundary=boundary", BodyPublishers.ofByteArray(form.toByteArray()));
	}

	Reply postWithoutCsrfToken(String path) {
		return send(HttpRequest.newBuilder(URI.create(address + path)).POST(BodyPublishers.noBody()));
	}

	Reply login(String email, String password) {
		return post("/api/login", Map.of("email", email, "password", password));
	}

	String cookie(String name) {
		return cookies.getCookieStore()
			.getCookies()
			.stream()
			.filter(cookie -> cookie.getName().equals(name))
			.map(HttpCookie::getValue)
			.findFirst()
			.orElse(null);
	}

	private Reply postRaw(String path, String contentType, BodyPublisher body) {
		if (cookie("XSRF-TOKEN") == null) {
			get("/api/session");
		}
		return send(HttpRequest.newBuilder(URI.create(address + path))
			.header("Content-Type", contentType)
			.header("X-XSRF-TOKEN", cookie("XSRF-TOKEN"))
			.POST(body));
	}

	private Reply send(HttpRequest.Builder request) {
		try {
			HttpResponse<String> response = http.send(request.build(), BodyHandlers.ofString());
			String body = response.body();
			return new Reply(response.statusCode(), JSON.readTree(body.isEmpty() ? "{}" : body), response);
		}
		catch (IOException ex) {
			throw new UncheckedIOException(ex);
		}
		catch (InterruptedException ex) {
			Thread.currentThread().interrupt();
			throw new IllegalStateException(ex);
		}
	}

}
