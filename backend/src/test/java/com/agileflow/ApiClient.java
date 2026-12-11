package com.agileflow;

import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;

import com.agileflow.TestUsers.TestUser;
import com.jayway.jsonpath.JsonPath;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

/** Sends requests to the real application, optionally as a signed-in user. */
final class ApiClient {

    record Response(int status, String body) {

        <T> T json(String path) {
            return JsonPath.read(body, path);
        }
    }

    private final MockMvc mvc;
    private final String token;

    private ApiClient(MockMvc mvc, String token) {
        this.mvc = mvc;
        this.token = token;
    }

    static ApiClient anonymous(WebApplicationContext context) {
        return new ApiClient(MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build(), null);
    }

    ApiClient as(TestUser user) {
        return new ApiClient(mvc, user.token());
    }

    Response get(String path, Object... ids) throws Exception {
        return send(HttpMethod.GET, path, null, ids);
    }

    Response post(String path, String body, Object... ids) throws Exception {
        return send(HttpMethod.POST, path, body, ids);
    }

    Response put(String path, String body, Object... ids) throws Exception {
        return send(HttpMethod.PUT, path, body, ids);
    }

    Response delete(String path, Object... ids) throws Exception {
        return send(HttpMethod.DELETE, path, null, ids);
    }

    Response send(HttpMethod method, String path, String body, Object... ids) throws Exception {
        var builder = request(method, path, ids);
        if (token != null) {
            builder.header("Authorization", "Bearer " + token);
        }
        if (body != null) {
            builder.contentType(MediaType.APPLICATION_JSON).content(body);
        }
        var response = mvc.perform(builder).andReturn().getResponse();
        return new Response(response.getStatus(), response.getContentAsString());
    }

    /** Sends a body with a content type other than JSON. */
    Response sendText(HttpMethod method, String path, String body) throws Exception {
        var builder = request(method, path).contentType(MediaType.TEXT_PLAIN).content(body);
        if (token != null) {
            builder.header("Authorization", "Bearer " + token);
        }
        var response = mvc.perform(builder).andReturn().getResponse();
        return new Response(response.getStatus(), response.getContentAsString());
    }
}
