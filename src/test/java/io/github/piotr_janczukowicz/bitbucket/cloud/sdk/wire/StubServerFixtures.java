package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.wire;

import static io.github.piotr_janczukowicz.http.HttpHeaderNames.CONTENT_TYPE;
import static java.nio.charset.StandardCharsets.UTF_8;

import io.github.piotr_janczukowicz.bitbucket.client.BitbucketAuthenticationProviders;
import io.github.piotr_janczukowicz.bitbucket.client.BitbucketClient;
import io.github.piotr_janczukowicz.bitbucket.client.BitbucketClientConfiguration;
import io.github.piotr_janczukowicz.bitbucket.client.BitbucketClients;
import io.github.piotr_janczukowicz.bitbucket.client.BitbucketFlavor;
import io.github.piotr_janczukowicz.test.http.StubHttpServer;
import io.github.piotr_janczukowicz.test.http.StubHttpServer.StubResponse;

public final class StubServerFixtures {

    public static final String API_ROOT = "/2.0";

    private static final String EMPTY_LIST = "{\"values\":[]}";

    private StubServerFixtures() {
        throw new UnsupportedOperationException("Utility class");
    }

    public static BitbucketClient client(final StubHttpServer server) {
        final BitbucketClientConfiguration configuration = BitbucketClientConfiguration.builder()
                .settings(settings -> settings.baseUri(server.baseUri()).allowInsecureHttp(true))
                .flavor(BitbucketFlavor.CLOUD)
                .build();
        return BitbucketClients.create(
                BitbucketAuthenticationProviders.accessToken("token-for-a-test"),
                "bitbucket-cloud-sdk-test/1.0",
                configuration);
    }

    public static StubResponse emptyPage() {
        return StubHttpServer.status(200)
                .header(CONTENT_TYPE, "application/json")
                .body(EMPTY_LIST.getBytes(UTF_8));
    }

    public static StubResponse emptyPageWithNext(final StubHttpServer server, final String path) {
        final String body = "{\"values\":[],\"next\":\"" + server.uri(path) + "?page=2\"}";
        return StubHttpServer.status(200)
                .header(CONTENT_TYPE, "application/json")
                .body(body.getBytes(UTF_8));
    }
}
