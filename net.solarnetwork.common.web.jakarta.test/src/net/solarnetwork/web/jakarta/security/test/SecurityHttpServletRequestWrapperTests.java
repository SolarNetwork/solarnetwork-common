/* ==================================================================
 * SecurityHttpServletRequestWrapperTests.java - 18/03/2022 11:46:41 AM
 * 
 * Copyright 2022 SolarNetwork.net Dev Team
 * 
 * This program is free software; you can redistribute it and/or 
 * modify it under the terms of the GNU General Public License as 
 * published by the Free Software Foundation; either version 2 of 
 * the License, or (at your option) any later version.
 * 
 * This program is distributed in the hope that it will be useful, 
 * but WITHOUT ANY WARRANTY; without even the implied warranty of 
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU 
 * General Public License for more details.
 * 
 * You should have received a copy of the GNU General Public License 
 * along with this program; if not, write to the Free Software 
 * Foundation, Inc., 59 Temple Place, Suite 330, Boston, MA 
 * 02111-1307 USA
 * ==================================================================
 */

package net.solarnetwork.web.jakarta.security.test;

import static java.lang.Integer.MAX_VALUE;
import static java.lang.String.format;
import static java.nio.charset.StandardCharsets.ISO_8859_1;
import static java.nio.charset.StandardCharsets.UTF_8;
import static net.solarnetwork.web.jakarta.security.SecurityHttpServletRequestWrapper.DEFAULT_COMPRESSIBLE_CONTENT_PATTERN;
import static net.solarnetwork.web.jakarta.security.SecurityHttpServletRequestWrapper.DEFAULT_MINIMUM_COMPRESS_LENGTH;
import static net.solarnetwork.web.jakarta.security.SecurityHttpServletRequestWrapper.DEFAULT_MINIMUM_SPOOL_LENGTH;
import static org.assertj.core.api.BDDAssertions.entry;
import static org.assertj.core.api.BDDAssertions.then;
import static org.assertj.core.api.BDDAssertions.thenThrownBy;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.is;
import java.io.BufferedOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.Arrays;
import java.util.Collections;
import org.apache.commons.codec.binary.Hex;
import org.apache.commons.codec.digest.DigestUtils;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.springframework.http.MediaType;
import org.springframework.util.StreamUtils;
import net.solarnetwork.web.jakarta.security.SecurityException;
import net.solarnetwork.web.jakarta.security.SecurityHttpServletRequestWrapper;

/**
 * Test cases for the {@link SecurityHttpServletRequestWrapper} class.
 * 
 * @author matt
 * @version 1.1
 */
public class SecurityHttpServletRequestWrapperTests {

	private static final String FORM_CONTENT = "nodeIds=901%2C902&archived=false&nodeIds=903";

	private Path spoolDir;

	@Before
	public void setup() throws IOException {
		spoolDir = Files.createTempDirectory("SecurityHttpServletRequestWrapperTests");
	}

	@After
	public void teardown() throws IOException {
		if ( spoolDir != null ) {
			Files.walkFileTree(spoolDir, new SimpleFileVisitor<Path>() {

				@Override
				public FileVisitResult visitFile(Path file, BasicFileAttributes attrs)
						throws IOException {
					Files.delete(file);
					return FileVisitResult.CONTINUE;
				}

			});
		}
	}

	private Path createTempFileOfSize(int size) throws IOException {
		Path tmp = Files.createTempFile(spoolDir, "SecurityHttpServletRequestWrapperTests-data-",
				".dat");
		int count = 0;
		byte[] buf = new byte[4096];
		Arrays.fill(buf, (byte) '0');
		try (OutputStream out = new BufferedOutputStream(Files.newOutputStream(tmp))) {
			while ( count < size ) {
				int len = buf.length;
				if ( count + len > size ) {
					len = size - count;
				}
				out.write(buf, 0, len);
				count += len;
			}
		}
		return tmp;
	}

	private void assertDigests(String msg, SecurityHttpServletRequestWrapper wrapper, String md5,
			String sha1, String sha256, String sha512) throws IOException {
		String actualMd5 = Hex.encodeHexString(wrapper.getContentMD5());
		String actualSha1 = Hex.encodeHexString(wrapper.getContentSHA1());
		String actualSha256 = Hex.encodeHexString(wrapper.getContentSHA256());
		String actualSha512 = Hex.encodeHexString(wrapper.getContentSHA512());

		assertThat(format("%s MD5", msg), actualMd5, is(md5));
		assertThat(format("%s SHA1", msg), actualSha1, is(sha1));
		assertThat(format("%s SHA-256", msg), actualSha256, is(sha256));
		assertThat(format("%s SHA-512", msg), actualSha512, is(sha512));

		// now verify returned stream content actually matches
		String streamActualSha256 = Hex.encodeHexString(DigestUtils.sha256(wrapper.getInputStream()));
		assertThat(format("%s InputStream SHA-256", msg), streamActualSha256, is(sha256));
	}

	@Test
	public void requestSmallerThanMinCompressLength() throws IOException {
		// GIVEN
		Path tmp = createTempFileOfSize(1024);
		try (InputStream in = Files.newInputStream(tmp)) {
			TestingHttpServletReqeust req = new TestingHttpServletReqeust("GET", "/foo/bar");
			req.setContentType(MediaType.APPLICATION_JSON_VALUE);
			req.setContentStream(in);
			SecurityHttpServletRequestWrapper wrapper = new SecurityHttpServletRequestWrapper(req,
					MAX_VALUE, true, DEFAULT_MINIMUM_COMPRESS_LENGTH,
					DEFAULT_COMPRESSIBLE_CONTENT_PATTERN, DEFAULT_MINIMUM_SPOOL_LENGTH, spoolDir);

			// WHEN
			// @formatter:off
			assertDigests("Digest", wrapper, 
					"9d0ef2e3d00a0793bd4c5f31b8ad9e8a", 
					"a0a32b159feca49e7b13b9a49ae0127ade587f8b", 
					"35ae5091b37e8f0f306833ef57a635f9dc06738d7f4e563a610eec2adb26fe28",
					"0b9222097e0efcf1beac88426ac09170482809784a82d201946c17a522d898a52633c183a5f99f44d4eea3cfe0c222a633e0e5a46bb09ef4d9aa8d27aadc01e9");
			// @formatter:on
		}
	}

	@Test
	public void requestSmallerThanSpoolLength_compressible() throws IOException {
		// GIVEN
		Path tmp = createTempFileOfSize(8192);
		try (InputStream in = Files.newInputStream(tmp)) {
			TestingHttpServletReqeust req = new TestingHttpServletReqeust("GET", "/foo/bar");
			req.setContentType(MediaType.APPLICATION_JSON_VALUE);
			req.setContentStream(in);
			SecurityHttpServletRequestWrapper wrapper = new SecurityHttpServletRequestWrapper(req,
					MAX_VALUE, true, DEFAULT_MINIMUM_COMPRESS_LENGTH,
					DEFAULT_COMPRESSIBLE_CONTENT_PATTERN, DEFAULT_MINIMUM_SPOOL_LENGTH, spoolDir);

			// WHEN
			// @formatter:off
			assertDigests("Digest", wrapper, 
					"c421804369c8b3777d33c46d7655abea", 
					"bd5fdf6bf5aa7db12d8cb6a4ee066adad41dc0d6", 
					"fc25464cfa116ccfe8bfcf9e8bc095b1e4cdcfc40e26ade2be58884bb6b648f2",
					"6ea807e6dbdd316882841cbddb4bbf7dc964598314da6d1e8559c797d917d6c9ffc7e04c93f58c4429829e741e6a70fc50f5ba57319c7caf4180442d524dccd5");
			// @formatter:on
		}
	}

	@Test
	public void requestSmallerThanSpoolLength_notCompressible() throws IOException {
		// GIVEN
		Path tmp = createTempFileOfSize(8192);
		try (InputStream in = Files.newInputStream(tmp)) {
			TestingHttpServletReqeust req = new TestingHttpServletReqeust("GET", "/foo/bar");
			req.setContentType(MediaType.APPLICATION_OCTET_STREAM_VALUE);
			req.setContentStream(in);
			SecurityHttpServletRequestWrapper wrapper = new SecurityHttpServletRequestWrapper(req,
					MAX_VALUE, true, DEFAULT_MINIMUM_COMPRESS_LENGTH,
					DEFAULT_COMPRESSIBLE_CONTENT_PATTERN, DEFAULT_MINIMUM_SPOOL_LENGTH, spoolDir);

			// WHEN
			// @formatter:off
			assertDigests("Digest", wrapper, 
					"c421804369c8b3777d33c46d7655abea", 
					"bd5fdf6bf5aa7db12d8cb6a4ee066adad41dc0d6", 
					"fc25464cfa116ccfe8bfcf9e8bc095b1e4cdcfc40e26ade2be58884bb6b648f2",
					"6ea807e6dbdd316882841cbddb4bbf7dc964598314da6d1e8559c797d917d6c9ffc7e04c93f58c4429829e741e6a70fc50f5ba57319c7caf4180442d524dccd5");
			// @formatter:on
		}
	}

	@Test
	public void requestSpools_compressible() throws IOException {
		// GIVEN
		Path tmp = createTempFileOfSize(1024 * 17);
		try (InputStream in = Files.newInputStream(tmp)) {
			TestingHttpServletReqeust req = new TestingHttpServletReqeust("GET", "/foo/bar");
			req.setContentType(MediaType.APPLICATION_JSON_VALUE);
			req.setContentStream(in);
			SecurityHttpServletRequestWrapper wrapper = new SecurityHttpServletRequestWrapper(req,
					MAX_VALUE, true, DEFAULT_MINIMUM_COMPRESS_LENGTH,
					DEFAULT_COMPRESSIBLE_CONTENT_PATTERN, 1024 * 16, spoolDir);

			// WHEN
			// @formatter:off
			assertDigests("Digest", wrapper, 
					"cfb1011114536da94b4e5d36f17aa1a1", 
					"454494d4e8b50a9e37de3fef36a37ec4d2e105de", 
					"cd4c234eeedb5c80f4ef34ad4776b35fd3accf76f5df1d95703087a50508ff5c",
					"99c29c637c47f64719dcd18f8bfdc332e55149722d825b73fa9e8f7e3001c842034e30a4174c8553c1bcbd4fcac8211c57f2c9efac4a92f0c622c620ac5a5eba");
			// @formatter:on
		}
	}

	@Test
	public void requestSpools_notCompressible() throws IOException {
		// GIVEN
		Path tmp = createTempFileOfSize(1024 * 17);
		try (InputStream in = Files.newInputStream(tmp)) {
			TestingHttpServletReqeust req = new TestingHttpServletReqeust("GET", "/foo/bar");
			req.setContentType(MediaType.APPLICATION_OCTET_STREAM_VALUE);
			req.setContentStream(in);
			SecurityHttpServletRequestWrapper wrapper = new SecurityHttpServletRequestWrapper(req,
					MAX_VALUE, true, DEFAULT_MINIMUM_COMPRESS_LENGTH,
					DEFAULT_COMPRESSIBLE_CONTENT_PATTERN, 1024 * 16, spoolDir);

			// WHEN
			// @formatter:off
			assertDigests("Digest", wrapper, 
					"cfb1011114536da94b4e5d36f17aa1a1", 
					"454494d4e8b50a9e37de3fef36a37ec4d2e105de", 
					"cd4c234eeedb5c80f4ef34ad4776b35fd3accf76f5df1d95703087a50508ff5c",
					"99c29c637c47f64719dcd18f8bfdc332e55149722d825b73fa9e8f7e3001c842034e30a4174c8553c1bcbd4fcac8211c57f2c9efac4a92f0c622c620ac5a5eba");
			// @formatter:on
		}
	}

	private static ContainerFormHttpServletRequest formRequest(String method, String content) {
		final ContainerFormHttpServletRequest req = new ContainerFormHttpServletRequest(method,
				"/foo/bar");
		req.setContentType(MediaType.APPLICATION_FORM_URLENCODED_VALUE);
		req.setContent(content.getBytes(UTF_8));
		return req;
	}

	@Test
	public void form_parametersAfterDigest() throws IOException {
		// GIVEN
		final ContainerFormHttpServletRequest req = formRequest("POST", FORM_CONTENT);
		final SecurityHttpServletRequestWrapper wrapper = new SecurityHttpServletRequestWrapper(req,
				MAX_VALUE);

		// WHEN
		final byte[] digest = wrapper.getContentSHA256();

		// THEN
		// @formatter:off
		then(digest)
			.as("Digest is of the raw request content")
			.isEqualTo(DigestUtils.sha256(FORM_CONTENT))
			;
		then(wrapper.getParameterMap())
			.as("All form parameters available, with values in order")
			.containsExactly(
				entry("nodeIds", new String[] {"901,902", "903"}),
				entry("archived", new String[] {"false"})
			)
			;
		then(wrapper.getParameter("nodeIds"))
			.as("First value returned")
			.isEqualTo("901,902")
			;
		then(wrapper.getParameterValues("nodeIds"))
			.as("All values returned")
			.containsExactly("901,902", "903")
			;
		then(Collections.list(wrapper.getParameterNames()))
			.as("All names returned")
			.containsExactly("nodeIds", "archived")
			;
		then(wrapper.getParameter("foo"))
			.as("Missing parameter is null")
			.isNull()
			;
		then(wrapper.getParameterValues("foo"))
			.as("Missing parameter values is null")
			.isNull()
			;
		then(StreamUtils.copyToString(wrapper.getInputStream(), UTF_8))
			.as("Content is still available after resolving parameters")
			.isEqualTo(FORM_CONTENT)
			;
		// @formatter:on
	}

	@Test
	public void form_parametersAfterDigest_queryParametersFirst() throws IOException {
		// GIVEN
		final ContainerFormHttpServletRequest req = formRequest("POST", FORM_CONTENT);
		req.addParameter("nodeIds", "1");
		req.addParameter("q", "2");
		final SecurityHttpServletRequestWrapper wrapper = new SecurityHttpServletRequestWrapper(req,
				MAX_VALUE);

		// WHEN
		wrapper.getContentSHA256();

		// THEN
		// @formatter:off
		then(wrapper.getParameterMap())
			.as("Query parameters come before form parameters")
			.containsExactly(
				entry("nodeIds", new String[] {"1", "901,902", "903"}),
				entry("q", new String[] {"2"}),
				entry("archived", new String[] {"false"})
			)
			;
		then(wrapper.getParameter("nodeIds"))
			.as("First value is from the query")
			.isEqualTo("1")
			;
		// @formatter:on
	}

	@Test
	public void form_parametersBeforeDigest() throws IOException {
		// GIVEN
		final ContainerFormHttpServletRequest req = formRequest("POST", FORM_CONTENT);
		final SecurityHttpServletRequestWrapper wrapper = new SecurityHttpServletRequestWrapper(req,
				MAX_VALUE);

		// WHEN
		final String before = wrapper.getParameter("nodeIds");
		final byte[] digest = wrapper.getContentSHA256();

		// THEN
		// @formatter:off
		then(before)
			.as("Parameter parsed by container")
			.isEqualTo("901,902")
			;
		then(digest)
			.as("Digest is of empty content because container has consumed it, as SNWS2 expects")
			.isEqualTo(DigestUtils.sha256(""))
			;
		then(wrapper.getParameterMap())
			.as("Parameters are not repeated")
			.containsExactly(
				entry("nodeIds", new String[] {"901,902", "903"}),
				entry("archived", new String[] {"false"})
			)
			;
		// @formatter:on
	}

	@Test
	public void form_parametersAfterDigest_decoding() throws IOException {
		// GIVEN
		final ContainerFormHttpServletRequest req = formRequest("POST",
				"a+b=c+d%26%3D%2B&&utf8=%E2%98%80&raw=\u2600&empty=&none&=noname&eq=a=b");
		final SecurityHttpServletRequestWrapper wrapper = new SecurityHttpServletRequestWrapper(req,
				MAX_VALUE);

		// WHEN
		wrapper.getContentSHA256();

		// THEN
		// @formatter:off
		then(wrapper.getParameterMap())
			.as("Names and values decoded, as UTF-8 by default")
			.containsExactly(
				entry("a b", new String[] {"c d&=+"}),
				entry("utf8", new String[] {"\u2600"}),
				entry("raw", new String[] {"\u2600"}),
				entry("empty", new String[] {""}),
				entry("none", new String[] {""}),
				entry("eq", new String[] {"a=b"})
			)
			;
		// @formatter:on
	}

	@Test
	public void form_parametersAfterDigest_characterEncoding() throws IOException {
		// GIVEN
		final ContainerFormHttpServletRequest req = formRequest("POST", "");
		req.setContentType("Application/X-WWW-Form-URLEncoded ; charset=ISO-8859-1");
		req.setContent("encoded=caf%E9&raw=caf\u00e9".getBytes(ISO_8859_1));
		final SecurityHttpServletRequestWrapper wrapper = new SecurityHttpServletRequestWrapper(req,
				MAX_VALUE);

		// WHEN
		wrapper.getContentSHA256();

		// THEN
		// @formatter:off
		then(wrapper.getParameterMap())
			.as("Request character encoding used")
			.containsExactly(
				entry("encoded", new String[] {"caf\u00e9"}),
				entry("raw", new String[] {"caf\u00e9"})
			)
			;
		// @formatter:on
	}

	@Test
	public void form_parametersAfterDigest_malformedEncoding() throws IOException {
		// GIVEN
		final ContainerFormHttpServletRequest req = formRequest("POST", "a=%zz");
		final SecurityHttpServletRequestWrapper wrapper = new SecurityHttpServletRequestWrapper(req,
				MAX_VALUE);

		// WHEN
		wrapper.getContentSHA256();

		// THEN
		// @formatter:off
		thenThrownBy(() -> wrapper.getParameter("a"))
			.as("Malformed content is refused, not silently dropped")
			.isInstanceOf(IllegalArgumentException.class)
			;
		// @formatter:on
	}

	@Test
	public void form_parametersAfterDigest_compressedAndSpooled() throws IOException {
		for ( int size : new int[] { 8192, 1024 * 32 } ) {
			// GIVEN
			final String value = "x".repeat(size);
			final ContainerFormHttpServletRequest req = formRequest("POST", "a=" + value + "&b=1");
			final SecurityHttpServletRequestWrapper wrapper = new SecurityHttpServletRequestWrapper(req,
					MAX_VALUE, true, DEFAULT_MINIMUM_COMPRESS_LENGTH,
					DEFAULT_COMPRESSIBLE_CONTENT_PATTERN, 1024 * 16, spoolDir);

			// WHEN
			wrapper.getContentSHA256();

			// THEN
			// @formatter:off
			then(wrapper.getParameterMap())
				.as("Parameters parsed from cached content of size %d", size)
				.containsExactly(
					entry("a", new String[] {value}),
					entry("b", new String[] {"1"})
				)
				;
			// @formatter:on
			wrapper.deleteCachedContent();
		}
	}

	@Test
	public void form_parametersAfterDigest_deletedContent() throws IOException {
		// GIVEN
		final ContainerFormHttpServletRequest req = formRequest("POST", FORM_CONTENT);
		req.addParameter("q", "2");
		final SecurityHttpServletRequestWrapper wrapper = new SecurityHttpServletRequestWrapper(req,
				MAX_VALUE);
		wrapper.getContentSHA256();
		wrapper.getParameterMap();

		// WHEN
		wrapper.deleteCachedContent();

		// THEN
		// @formatter:off
		then(wrapper.getParameterMap())
			.as("Form parameters deleted along with cached content")
			.containsExactly(entry("q", new String[] {"2"}))
			;
		// @formatter:on
	}

	@Test
	public void form_tooLarge() {
		// GIVEN
		final ContainerFormHttpServletRequest req = formRequest("POST", FORM_CONTENT);
		final SecurityHttpServletRequestWrapper wrapper = new SecurityHttpServletRequestWrapper(req,
				FORM_CONTENT.length() - 1);

		// THEN
		// @formatter:off
		thenThrownBy(wrapper::getContentSHA256)
			.as("Maximum length still enforced")
			.isInstanceOf(SecurityException.class)
			;
		// @formatter:on
	}

	@Test
	public void notFormPost_parametersAfterDigest() throws IOException {
		for ( String[] methodAndType : new String[][] {
				// containers parse form content for POST only
				{ "PUT", MediaType.APPLICATION_FORM_URLENCODED_VALUE },
				{ "POST", MediaType.APPLICATION_JSON_VALUE },
				{ "POST", MediaType.MULTIPART_FORM_DATA_VALUE + "; boundary=abc" },
				{ "POST", null } } ) {
			// GIVEN
			final ContainerFormHttpServletRequest req = formRequest(methodAndType[0], FORM_CONTENT);
			req.setContentType(methodAndType[1]);
			req.addParameter("q", "2");
			final SecurityHttpServletRequestWrapper wrapper = new SecurityHttpServletRequestWrapper(req,
					MAX_VALUE);

			// WHEN
			wrapper.getContentSHA256();

			// THEN
			// @formatter:off
			then(wrapper.getParameterMap())
				.as("Content of %s %s not parsed as a form", (Object[])methodAndType)
				.containsExactly(entry("q", new String[] {"2"}))
				;
			// @formatter:on
		}
	}

}
