/*
 * Copyright 2022 OPS4J.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package org.ops4j.pax.web.service.jetty.internal;

import org.eclipse.jetty.ee11.servlet.SessionHandler;
import org.eclipse.jetty.http.HttpCookie;
import org.eclipse.jetty.server.Request;
import org.eclipse.jetty.server.Response;
import org.eclipse.jetty.server.Session;
import org.eclipse.jetty.session.ManagedSession;
import org.eclipse.jetty.session.SessionIdManager;
import org.eclipse.jetty.util.Callback;
import org.ops4j.pax.web.service.spi.servlet.OsgiHttpServletRequestWrapper;

public class PaxWebSessionHandler extends SessionHandler {

	public static final ThreadLocal<Request> CURRENT_REQUEST = new ThreadLocal<>();

	@Override
	public void setSessionIdManager(SessionIdManager sessionIdManager) {
		super.setSessionIdManager(sessionIdManager);
		if (sessionIdManager instanceof PaxWebSessionIdManager paxWebSessionIdManager) {
			paxWebSessionIdManager.setSessionManager(this);
		}
	}

	@Override
	public HttpCookie getSessionCookie(ManagedSession session, boolean requestIsSecure) {
		HttpCookie cookie = super.getSessionCookie(session, requestIsSecure);
		if (cookie != null) {
			String id = getExtendedId(cookie.getValue());
			return HttpCookie.from(cookie.getName(), id, getSessionCookieAttributes());
		}
		return null;
	}

	@Override
	public boolean handle(Request request, Response response, Callback callback) throws Exception {
		try {
			CURRENT_REQUEST.set(request);
			return super.handle(request, response, callback);
		} finally {
			CURRENT_REQUEST.remove();
		}
	}

	@Override
	protected RequestedSession resolveRequestedSessionId(Request request) {
		try {
			OsgiHttpServletRequestWrapper.CHECKING_SESSION_VALIDITY.set(true);
			return super.resolveRequestedSessionId(request);
		} finally {
			OsgiHttpServletRequestWrapper.CHECKING_SESSION_VALIDITY.remove();
		}
	}

	@Override
	public String encodeURI(Request request, String uri, boolean cookiesInUse) {
		String encoded = super.encodeURI(request, uri, cookiesInUse);
		String prefix = getSessionIdPathParameterNamePrefix();
		int loc = encoded == null ? -1 : encoded.indexOf(prefix);
		Session session = request.getSession(false);
		if (loc >= 0 && session != null) {
			String osgiExtendedId = session.getExtendedId();
			String suffix = PaxWebSessionIdManager.getSessionIdSuffix(request);
			String extendedId = osgiExtendedId.replace(suffix, "");
			return encoded.replace(osgiExtendedId, extendedId);
		}
		return encoded;
	}

	@Override
	public ManagedSession getManagedSession(String extendedId) {
		Request request = CURRENT_REQUEST.get();
		if (request == null) {
			return super.getManagedSession(extendedId);
		}
		String id = getSessionIdManager().getId(extendedId);
		String sessionIdSuffix = PaxWebSessionIdManager.getSessionIdSuffix(request);
		String ctxId = id.endsWith(sessionIdSuffix) ? id : id + sessionIdSuffix;
		Boolean checking = OsgiHttpServletRequestWrapper.CHECKING_SESSION_VALIDITY.get();
		try {
			OsgiHttpServletRequestWrapper.CHECKING_SESSION_VALIDITY.remove();
			return super.getManagedSession(getSessionIdManager().getExtendedId(ctxId, request));
		} finally {
			if (checking == null) {
				OsgiHttpServletRequestWrapper.CHECKING_SESSION_VALIDITY.remove();
			} else {
				OsgiHttpServletRequestWrapper.CHECKING_SESSION_VALIDITY.set(checking);
			}
		}
	}

	@Override
	public void renewSessionId(String oldId, String oldExtendedId, String newId, String newExtendedId) {
		int id1 = oldId.indexOf("~");
		int id2 = oldExtendedId.indexOf("~");
		int id3 = newId.indexOf("~");
		int id4 = newExtendedId.indexOf("~");
		if (id1 > 0 && id2 > 0 && id3 == -1 && id4 == -1) {
			String s1 = oldId.substring(id1);
			String s2 = oldExtendedId.substring(id2);
			super.renewSessionId(oldId, oldExtendedId, newId + s1, newExtendedId + s2);
		} else {
			super.renewSessionId(oldId, oldExtendedId, newId, newExtendedId);
		}
	}

	public String getExtendedId(String eid) {
		int tilde = eid.indexOf("~");
		if (tilde == -1) {
			return eid;
		}
		int dot = eid.lastIndexOf(".");
		if (dot == -1) {
			return eid.substring(0, tilde);
		}
		return eid.substring(0, tilde) + eid.substring(dot);
	}

}
