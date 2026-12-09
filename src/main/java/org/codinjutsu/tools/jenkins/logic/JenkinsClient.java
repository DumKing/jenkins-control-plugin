package org.codinjutsu.tools.jenkins.logic;

import com.offbytwo.jenkins.model.BaseModel;
import org.apache.http.HttpResponse;
import org.apache.http.NameValuePair;
import org.apache.http.entity.ContentType;
import org.codinjutsu.tools.jenkins.security.SecurityClient;
import org.jetbrains.annotations.NotNull;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.util.List;
import java.util.Map;
import java.util.function.UnaryOperator;

/**
 * Jenkins client which maps absolute URLs reported by Jenkins (e.g. an internal URL behind a reverse proxy)
 * to the configured server address before sending a request.
 * <p>
 * jenkins-client follows URLs from Jenkins responses (e.g. {@code build.details()}), which would otherwise point
 * to a host not reachable from the IDE.
 */
public class JenkinsClient extends com.offbytwo.jenkins.client.JenkinsHttpClient {

    private final @NotNull UnaryOperator<String> urlMapper;

    public JenkinsClient(URI uri, SecurityClient securityClient) {
        this(uri, securityClient, UnaryOperator.identity());
    }

    public JenkinsClient(URI uri, SecurityClient securityClient, @NotNull UnaryOperator<String> urlMapper) {
        super(uri, securityClient.getHttpClient());
        this.urlMapper = urlMapper;
        setLocalContext(securityClient.getHttpClientContext());
    }

    String mapPath(String path) {
        return path == null ? null : urlMapper.apply(path);
    }

    @Override
    public <T extends BaseModel> T get(String path, Class<T> cls) throws IOException {
        return super.get(mapPath(path), cls);
    }

    @Override
    public String get(String path) throws IOException {
        return super.get(mapPath(path));
    }

    @Override
    public InputStream getFile(URI path) throws IOException {
        return super.getFile(path == null ? null : URI.create(mapPath(path.toString())));
    }

    @Override
    public <R extends BaseModel, D> R post(String path, D data, Class<R> cls, Map<String, File> fileParams,
                                           boolean crumbFlag) throws IOException {
        return super.post(mapPath(path), data, cls, fileParams, crumbFlag);
    }

    @Override
    public void post_form(String path, Map<String, String> data, boolean crumbFlag) throws IOException {
        super.post_form(mapPath(path), data, crumbFlag);
    }

    @Override
    public HttpResponse post_form_with_result(String path, List<NameValuePair> data, boolean crumbFlag) throws IOException {
        return super.post_form_with_result(mapPath(path), data, crumbFlag);
    }

    @Override
    public String post_xml(String path, String xml_data, boolean crumbFlag) throws IOException {
        return super.post_xml(mapPath(path), xml_data, crumbFlag);
    }

    @Override
    public String post_text(String path, String textData, ContentType contentType, boolean crumbFlag)
            throws IOException {
        return super.post_text(mapPath(path), textData, contentType, crumbFlag);
    }
}
