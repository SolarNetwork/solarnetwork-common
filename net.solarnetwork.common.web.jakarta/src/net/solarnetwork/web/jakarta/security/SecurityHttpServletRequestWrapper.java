/* ==================================================================
 * SecurityHttpServletRequestWrapper.java - Oct 4, 2014 3:54:59 PM
 *
 * Copyright 2007-2014 SolarNetwork.net Dev Team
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

package net.solarnetwork.web.jakarta.security;

import static java.nio.charset.StandardCharsets.UTF_8;
import static java.nio.file.Files.createTempFile;
import static net.solarnetwork.util.ObjectUtils.requireNonNullProperty;
import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.net.URLDecoder;
import java.nio.charset.Charset;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Enumeration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;
import org.apache.commons.codec.digest.DigestUtils;
import org.jspecify.annotations.Nullable;
import org.springframework.http.MediaType;
import org.springframework.util.StreamUtils;
import org.springframework.util.StringUtils;
import jakarta.servlet.ReadListener;
import jakarta.servlet.ServletInputStream;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;

/**
 * {@link HttpServletRequestWrapper} to aid in computing hash values for the
 * request content.
 *
 * <p>
 * Computing a hash value reads the request content, after which the servlet
 * container can not parse the parameters of an
 * {@literal application/x-www-form-urlencoded} {@code POST} request from it.
 * The parameter methods of this class make up for that, by parsing the
 * parameters from the content cached by this class. If the container parses the
 * parameters first then it is the content that is not available, and the hash
 * values are those of empty content.
 * </p>
 *
 * @author matt
 * @version 2.1
 * @since 1.11
 */
public class SecurityHttpServletRequestWrapper extends HttpServletRequestWrapper {

	/** The {@code minimumCompressLength} property default value. */
	public static final int DEFAULT_MINIMUM_COMPRESS_LENGTH = 4096;

	/**
	 * The {@code minimumSpoolLength} property default value.
	 *
	 * @since 1.2
	 */
	public static final int DEFAULT_MINIMUM_SPOOL_LENGTH = 1024 * 64;

	/**
	 * The {@code compressibleContentTypePattern} property default value.
	 *
	 * @since 1.2
	 */
	public static final Pattern DEFAULT_COMPRESSIBLE_CONTENT_PATTERN = Pattern.compile(
			"(?:text/.*|application/(?:.*\\+)?(?:json|xml|x-www-form-urlencoded)\\b.*|multipart/form-data\\b.*)",
			Pattern.CASE_INSENSITIVE);

	private static Path defaultSpoolDirectory() {
		String p = System.getProperty("java.io.tmpdir");
		if ( p == null ) {
			p = "/var/tmp";
		}
		return Paths.get(p);
	}

	private final int maximumLength;
	private final boolean compressBody;
	private final int minimumCompressLength;
	private final Pattern compressibleContentTypePattern;
	private final int minimumSpoolLength;
	private final Path spoolDirectory;

	private boolean requestBodyCached;
	private boolean cachedRequestBodyCompressed;
	private byte @Nullable [] cachedRequestBody;
	private @Nullable Path cachedRequestFile;

	private byte @Nullable [] cachedMD5;
	private byte @Nullable [] cachedSHA1;
	private byte @Nullable [] cachedSHA256;
	private byte @Nullable [] cachedSHA512;
	private @Nullable Map<String, String[]> cachedParameterMap;

	/**
	 * Construct from a request.
	 *
	 * @param request
	 *        the request to wrap
	 * @param maxLength
	 *        the maximum body length allowed (in bytes)
	 */
	public SecurityHttpServletRequestWrapper(HttpServletRequest request, int maxLength) {
		this(request, maxLength, true);
	}

	/**
	 * Construct from a request.
	 *
	 * @param request
	 *        the request to wrap
	 * @param maxLength
	 *        the maximum body length allowed (in bytes)
	 * @param compressBody
	 *        {@literal true} to compress the cached body in memory,
	 *        {@literal false} to not compress
	 * @since 1.1
	 */
	public SecurityHttpServletRequestWrapper(HttpServletRequest request, int maxLength,
			boolean compressBody) {
		this(request, maxLength, compressBody, DEFAULT_MINIMUM_COMPRESS_LENGTH);
	}

	/**
	 * Construct from a request.
	 *
	 * <p>
	 * The {@link #DEFAULT_COMPRESSIBLE_CONTENT_PATTERN} pattern will be used
	 * and the {@link #DEFAULT_MINIMUM_SPOOL_LENGTH} value will be used with the
	 * default spool directory set to the value of the {@literal java.io.tmpdir}
	 * system property.
	 * </p>
	 *
	 * @param request
	 *        the request to wrap
	 * @param maxLength
	 *        the maximum body length allowed (in bytes)
	 * @param compressBody
	 *        {@literal true} to compress the cached body in memory,
	 *        {@literal false} to not compress
	 * @param minimumCompressLength
	 *        The minimum size (in bytes) a request body must be before
	 *        compressing it.
	 * @since 1.1
	 */
	public SecurityHttpServletRequestWrapper(HttpServletRequest request, int maxLength,
			boolean compressBody, int minimumCompressLength) {
		this(request, maxLength, compressBody, minimumCompressLength,
				DEFAULT_COMPRESSIBLE_CONTENT_PATTERN, DEFAULT_MINIMUM_SPOOL_LENGTH,
				defaultSpoolDirectory());
	}

	/**
	 * Construct from a request.
	 *
	 * @param request
	 *        the request to wrap
	 * @param maxLength
	 *        the maximum body length allowed (in bytes)
	 * @param compressBody
	 *        {@literal true} to compress the cached body in memory,
	 *        {@literal false} to not compress
	 * @param minimumCompressLength
	 *        The minimum size (in bytes) a request body must be before
	 *        compressing it.
	 * @param compressibleContentTypePattern
	 *        A pattern to match against content type values to allow
	 *        compressing, or {@code null} to compress anything.
	 * @param minimumSpoolLength
	 *        The minimum size (in bytes) a request body must be before spooling
	 *        to content to disk.
	 * @param spoolDirectory
	 *        the directory to create spooled (temporary) files, or {@code null}
	 *        to never spool to disk
	 * @since 1.2
	 */
	public SecurityHttpServletRequestWrapper(HttpServletRequest request, int maxLength,
			boolean compressBody, int minimumCompressLength, Pattern compressibleContentTypePattern,
			int minimumSpoolLength, Path spoolDirectory) {
		super(request);
		this.maximumLength = maxLength;
		this.compressBody = compressBody;
		this.minimumCompressLength = minimumCompressLength;
		this.compressibleContentTypePattern = compressibleContentTypePattern;
		this.minimumSpoolLength = minimumSpoolLength;
		this.spoolDirectory = spoolDirectory;
	}

	private boolean canCompressContent() {
		boolean result = true;
		if ( compressibleContentTypePattern != null ) {
			String contentType = getContentType();
			if ( contentType != null ) {
				result = compressibleContentTypePattern.matcher(contentType).matches();
			}
		}
		return result;
	}

	private void cacheRequestBody() throws IOException {
		if ( requestBodyCached ) {
			return;
		}
		requestBodyCached = true;

		final boolean canCompressBody = canCompressContent();

		// compute and cache all digest values while we read the stream
		final MessageDigest md5 = DigestUtils.getMd5Digest();
		final MessageDigest sha1 = DigestUtils.getSha1Digest();
		final MessageDigest sha256 = DigestUtils.getSha256Digest();
		final MessageDigest sha512 = DigestUtils.getSha512Digest();
		final MessageDigest[] digests = new MessageDigest[] { md5, sha1, sha256, sha512 };

		// save the request body as gzip data to reduce RAM use and allow for larger request body sizes
		InputStream in = super.getInputStream();
		ByteArrayOutputStream ramBuffer = new ByteArrayOutputStream(4096);
		OutputStream spool = null;
		GZIPOutputStream zip = null;
		try {
			int byteCount = 0;
			byte[] buffer = new byte[4096];
			int bytesRead = -1;
			while ( (bytesRead = in.read(buffer)) != -1 ) {
				for ( MessageDigest md : digests ) {
					md.update(buffer, 0, bytesRead);
				}
				OutputStream out = (zip != null ? zip : spool != null ? spool : ramBuffer);
				out.write(buffer, 0, bytesRead);
				byteCount += bytesRead;
				if ( byteCount > this.maximumLength ) {
					throw new SecurityException("Request body too large.");
				}
				if ( spool == null && spoolDirectory != null && byteCount >= minimumSpoolLength ) {
					// switch to spool file now; first write current buffer
					cachedRequestFile = createTempFile(spoolDirectory,
							"SecurityHttpServletRequestWrapper-", ".dat");
					spool = new BufferedOutputStream(Files.newOutputStream(cachedRequestFile));
					InputStream tmpIn = null;
					GZIPOutputStream newZip = null;
					try {
						if ( compressBody && canCompressBody ) {
							newZip = new GZIPOutputStream(spool);
						}
						if ( zip != null ) {
							// have to re-compress to spool file now
							zip.flush();
							zip.finish();
							tmpIn = new GZIPInputStream(
									new ByteArrayInputStream(ramBuffer.toByteArray()));
						} else {
							tmpIn = new ByteArrayInputStream(ramBuffer.toByteArray());
						}
						StreamUtils.copy(tmpIn, newZip != null ? newZip : spool);
					} finally {
						if ( tmpIn != null ) {
							try {
								tmpIn.close();
							} catch ( IOException tmpEx ) {
								// ignore
							}
						}
						if ( newZip != null ) {
							zip = newZip;
						}
					}
				} else if ( zip == null && spool == null && compressBody && canCompressBody
						&& byteCount >= minimumCompressLength ) {
					// switch to compression now
					byte[] currBytes = ramBuffer.toByteArray();
					ramBuffer.reset();
					zip = new GZIPOutputStream(ramBuffer);
					zip.write(currBytes);
					cachedRequestBodyCompressed = true;
				}
			}
			if ( zip != null ) {
				zip.flush();
				zip.finish();
			}
		} catch ( IOException e ) {
			// ignore this and continue
		} finally {
			cachedMD5 = md5.digest();
			cachedSHA1 = sha1.digest();
			cachedSHA256 = sha256.digest();
			cachedSHA512 = sha512.digest();
			if ( cachedRequestFile == null ) {
				cachedRequestBody = ramBuffer.toByteArray();
			}
			try {
				in.close();
			} catch ( IOException ex ) {
			}
			if ( zip != null ) {
				try {
					zip.close();
				} catch ( IOException ex ) {
				}
			}
			try {
				ramBuffer.close();
			} catch ( IOException ex ) {
			}
			if ( spool != null ) {
				try {
					spool.close();
				} catch ( IOException ex ) {
				}
			}
		}
	}

	/**
	 * Compute the MD5 hash of the request body.
	 *
	 * @return the MD5 hash
	 * @throws IOException
	 *         if an IO exception occurs
	 * @throws SecurityException
	 *         if the request content length is larger than the configured
	 *         {@code maximumLength}
	 */
	public byte[] getContentMD5() throws IOException {
		if ( cachedMD5 != null ) {
			return cachedMD5;
		}
		cacheRequestBody();
		return requireNonNullProperty(cachedMD5, "MD5");
	}

	/**
	 * Compute the SHA1 hash of the request body.
	 *
	 * @return the SHA1 hash
	 * @throws IOException
	 *         if an IO exception occurs
	 * @throws SecurityException
	 *         if the request content length is larger than the configured
	 *         {@code maximumLength}
	 */
	public byte[] getContentSHA1() throws IOException {
		if ( cachedSHA1 != null ) {
			return cachedSHA1;
		}
		cacheRequestBody();
		return requireNonNullProperty(cachedSHA1, "SHA-1");
	}

	/**
	 * Compute the SHA-256 hash of the request body.
	 *
	 * @return the SHA-256 hash, or {@code null} if there is no request content
	 * @throws IOException
	 *         if an IO exception occurs
	 * @throws SecurityException
	 *         if the request content length is larger than the configured
	 *         {@code maximumLength}
	 */
	public byte[] getContentSHA256() throws IOException {
		if ( cachedSHA256 != null ) {
			return cachedSHA256;
		}
		cacheRequestBody();
		return requireNonNullProperty(cachedSHA256, "SHA-256");
	}

	/**
	 * Compute the SHA-512 hash of the request body.
	 *
	 * @return the SHA-512 hash, or {@code null} if there is no request content
	 * @throws IOException
	 *         if an IO exception occurs
	 * @throws SecurityException
	 *         if the request content length is larger than the configured
	 *         {@code maximumLength}
	 * @since 1.3
	 */
	public byte[] getContentSHA512() throws IOException {
		if ( cachedSHA512 != null ) {
			return cachedSHA512;
		}
		cacheRequestBody();
		return requireNonNullProperty(cachedSHA512, "SHA-512");
	}

	private InputStream cachedRequestInputStream() throws IOException {
		InputStream in = (cachedRequestFile != null
				? new BufferedInputStream(Files.newInputStream(cachedRequestFile))
				: new ByteArrayInputStream(cachedRequestBody));
		return (cachedRequestBodyCompressed ? new GZIPInputStream(in) : in);
	}

	@Override
	public ServletInputStream getInputStream() throws IOException {
		if ( requestBodyCached ) {
			return new ServletInputStream() {

				final private InputStream is = cachedRequestInputStream();

				@Override
				public int read() throws IOException {
					return is.read();
				}

				@Override
				public int read(byte[] b) throws IOException {
					return is.read(b);
				}

				@Override
				public int read(byte[] b, int off, int len) throws IOException {
					return is.read(b, off, len);
				}

				@Override
				public boolean isFinished() {
					try {
						return is.available() < 1;
					} catch ( IOException e ) {
						return false;
					}
				}

				@Override
				public boolean isReady() {
					return true;
				}

				@Override
				public void setReadListener(ReadListener listener) {
					// ignore
				}
			};
		}
		return super.getInputStream();
	}

	private boolean hasCachedForm() {
		if ( !requestBodyCached || (cachedRequestFile == null
				&& (cachedRequestBody == null || cachedRequestBody.length < 1)) ) {
			return false;
		}
		// containers parse parameters from the content of POST requests only
		final String contentType = getContentType();
		if ( contentType == null || !"POST".equals(getMethod()) ) {
			return false;
		}
		final int paramIdx = contentType.indexOf(';');
		return MediaType.APPLICATION_FORM_URLENCODED_VALUE.equalsIgnoreCase(
				(paramIdx < 0 ? contentType : contentType.substring(0, paramIdx)).trim());
	}

	/**
	 * Get the request parameters when the cached request body holds form
	 * parameters the container could not parse.
	 *
	 * @return the container's (query) parameters followed by the form
	 *         parameters, or {@code null} if the container's parameters are
	 *         complete
	 */
	private @Nullable Map<String, String[]> cachedFormParameterMap() {
		if ( !hasCachedForm() ) {
			return null;
		}
		Map<String, String[]> result = cachedParameterMap;
		if ( result == null ) {
			result = parseCachedForm(super.getParameterMap());
			cachedParameterMap = result;
		}
		return result;
	}

	private Map<String, String[]> parseCachedForm(Map<String, String[]> queryParameters) {
		final String encoding = getCharacterEncoding();
		final Charset charset = (encoding != null ? Charset.forName(encoding) : UTF_8);
		final String form;
		try (InputStream in = cachedRequestInputStream()) {
			form = StreamUtils.copyToString(in, charset);
		} catch ( IOException e ) {
			throw new UncheckedIOException("Error reading cached form content.", e);
		}

		final Map<String, List<String>> parameters = new LinkedHashMap<>();
		for ( Map.Entry<String, String[]> e : queryParameters.entrySet() ) {
			parameters.put(e.getKey(), new ArrayList<>(Arrays.asList(e.getValue())));
		}
		for ( String parameter : StringUtils.tokenizeToStringArray(form, "&", false, true) ) {
			final int valueIdx = parameter.indexOf('=');
			final String name = URLDecoder
					.decode(valueIdx < 0 ? parameter : parameter.substring(0, valueIdx), charset);
			final String value = (valueIdx < 0 ? ""
					: URLDecoder.decode(parameter.substring(valueIdx + 1), charset));
			if ( !name.isEmpty() ) {
				parameters.computeIfAbsent(name, k -> new ArrayList<>(1)).add(value);
			}
		}

		final Map<String, String[]> result = new LinkedHashMap<>(parameters.size());
		for ( Map.Entry<String, List<String>> e : parameters.entrySet() ) {
			result.put(e.getKey(), e.getValue().toArray(String[]::new));
		}
		return Collections.unmodifiableMap(result);
	}

	@Override
	public @Nullable String getParameter(String name) {
		final Map<String, String[]> parameters = cachedFormParameterMap();
		if ( parameters == null ) {
			return super.getParameter(name);
		}
		final String[] values = parameters.get(name);
		return (values != null && values.length > 0 ? values[0] : null);
	}

	@Override
	public Map<String, String[]> getParameterMap() {
		final Map<String, String[]> parameters = cachedFormParameterMap();
		return (parameters != null ? parameters : super.getParameterMap());
	}

	@Override
	public Enumeration<String> getParameterNames() {
		final Map<String, String[]> parameters = cachedFormParameterMap();
		return (parameters != null ? Collections.enumeration(parameters.keySet())
				: super.getParameterNames());
	}

	@Override
	public String @Nullable [] getParameterValues(String name) {
		final Map<String, String[]> parameters = cachedFormParameterMap();
		return (parameters != null ? parameters.get(name) : super.getParameterValues(name));
	}

	/**
	 * Immediately delete any cached request body content.
	 *
	 * @throws IOException
	 *         if any IO error occurs
	 */
	public void deleteCachedContent() throws IOException {
		if ( cachedRequestFile != null ) {
			Files.deleteIfExists(cachedRequestFile);
		}
		if ( cachedRequestBody != null ) {
			cachedRequestBody = null;
		}
		cachedParameterMap = null;
		requestBodyCached = false;
	}

}
