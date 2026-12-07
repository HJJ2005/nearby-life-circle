package com.hjj.utils;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

class LoginInterceptorTest {

    private final LoginInterceptor interceptor =
            new LoginInterceptor(mock(StringRedisTemplate.class));

    @AfterEach
    void clearUserContext() {
        UserHolder.removeUser();
    }

    @Test
    void publicPlaceReadDoesNotRequireLogin() throws Exception {
        MockHttpServletRequest request = request("GET", "/api/v1/places/12");
        MockHttpServletResponse response = new MockHttpServletResponse();

        assertTrue(interceptor.preHandle(request, response, new Object()));
        assertEquals(200, response.getStatus());
    }

    @Test
    void publicFeedReadDoesNotMakeWriteEndpointsPublic() throws Exception {
        MockHttpServletRequest publicRequest = request("GET", "/api/v1/posts/hot");
        MockHttpServletRequest writeRequest = request("POST", "/api/v1/posts");
        MockHttpServletResponse publicResponse = new MockHttpServletResponse();
        MockHttpServletResponse writeResponse = new MockHttpServletResponse();

        assertTrue(interceptor.preHandle(publicRequest, publicResponse, new Object()));
        assertFalse(interceptor.preHandle(writeRequest, writeResponse, new Object()));
        assertEquals(401, writeResponse.getStatus());
    }

    @Test
    void commentListIsPublicButCommentCreationRequiresLogin() throws Exception {
        MockHttpServletRequest publicRequest = request("GET", "/api/v1/comments/12");
        MockHttpServletRequest writeRequest = request("POST", "/api/v1/comments/12");
        MockHttpServletResponse publicResponse = new MockHttpServletResponse();
        MockHttpServletResponse writeResponse = new MockHttpServletResponse();

        assertTrue(interceptor.preHandle(publicRequest, publicResponse, new Object()));
        assertFalse(interceptor.preHandle(writeRequest, writeResponse, new Object()));
        assertEquals(401, writeResponse.getStatus());
    }

    @Test
    void personalFeedIsNotPublic() throws Exception {
        MockHttpServletRequest request = request("GET", "/api/v1/posts/of/me");
        MockHttpServletResponse response = new MockHttpServletResponse();

        assertFalse(interceptor.preHandle(request, response, new Object()));
        assertEquals(401, response.getStatus());
    }

    private static MockHttpServletRequest request(String method, String path) {
        MockHttpServletRequest request = new MockHttpServletRequest(method, path);
        request.setRequestURI(path);
        return request;
    }
}
