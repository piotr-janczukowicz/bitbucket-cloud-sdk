package io.github.piotr_janczukowicz.bitbucket.cloud.sdk;

import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.wire.WireCall.get;
import static org.assertj.core.api.Assertions.assertThatCode;

import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.wire.WireCall;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.wire.WireSweep;
import io.github.piotr_janczukowicz.test.http.StubHttpServer;
import io.github.piotr_janczukowicz.testsupport.IntegrationTest;
import java.util.stream.Stream;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

@IntegrationTest
class BitbucketSdkWireTest {

    @RegisterExtension
    static final StubHttpServer HTTP = new StubHttpServer();

    static Stream<WireCall> calls() {
        return Stream.of(
                get("user", "/users/%7Bu-1%7D", sdk -> sdk.user("{u-1}")),
                get("me.profile", "/user", sdk -> sdk.me().profile()));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("calls")
    void call_shouldSendItsRequest_whenInvoked(final WireCall call) {
        assertThatCode(() -> WireSweep.run(HTTP, call)).doesNotThrowAnyException();
    }
}
