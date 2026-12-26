/* ==================================================================
 * ContainerFormHttpServletRequest.java - 27/12/2026 7:20:14 am
 *
 * Copyright 2026 SolarNetwork.net Dev Team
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

import static java.nio.charset.StandardCharsets.UTF_8;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URLDecoder;
import java.util.Enumeration;
import java.util.Map;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.util.StreamUtils;
import jakarta.servlet.ServletInputStream;

/**
 * Extension of {@link MockHttpServletRequest} that treats form content like a
 * servlet container does.
 *
 * <p>
 * The mock request keeps its parameters apart from its content. A container
 * parses the parameters of a form {@code POST} from the request content, the
 * first time any parameter is asked for, and only if nothing else has asked for
 * the content by then. Parameters added directly to this request stand in for
 * those of the query string.
 * </p>
 *
 * @author matt
 * @version 1.0
 */
public class ContainerFormHttpServletRequest extends MockHttpServletRequest {

	private boolean contentRequested;
	private boolean formParsed;

	/**
	 * Constructor.
	 *
	 * @param method
	 *        the request method
	 * @param requestURI
	 *        the request URI
	 */
	public ContainerFormHttpServletRequest(String method, String requestURI) {
		super(method, requestURI);
	}

	private void parseForm() {
		if ( formParsed || contentRequested || !"POST".equals(getMethod()) || getContentType() == null
				|| !getContentType().startsWith(MediaType.APPLICATION_FORM_URLENCODED_VALUE) ) {
			return;
		}
		formParsed = true;
		try {
			final String form = StreamUtils.copyToString(super.getInputStream(), UTF_8);
			for ( String pair : form.split("&") ) {
				final String[] components = pair.split("=", 2);
				addParameter(URLDecoder.decode(components[0], UTF_8),
						components.length < 2 ? "" : URLDecoder.decode(components[1], UTF_8));
			}
		} catch ( IOException e ) {
			throw new UncheckedIOException(e);
		}
	}

	@Override
	public ServletInputStream getInputStream() {
		contentRequested = true;
		return super.getInputStream();
	}

	@Override
	public String getParameter(String name) {
		parseForm();
		return super.getParameter(name);
	}

	@Override
	public Enumeration<String> getParameterNames() {
		parseForm();
		return super.getParameterNames();
	}

	@Override
	public String[] getParameterValues(String name) {
		parseForm();
		return super.getParameterValues(name);
	}

	@Override
	public Map<String, String[]> getParameterMap() {
		parseForm();
		return super.getParameterMap();
	}

}
