package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.wire;

import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.BitbucketSdk;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.Repository;

public final class WireTarget {

    public static final String WORKSPACE = "my-workspace";
    public static final String NAME = "hello-world";
    public static final String REPO = "/repositories/" + WORKSPACE + "/" + NAME;

    private WireTarget() {
        throw new UnsupportedOperationException("Utility class");
    }

    public static Repository repository(final BitbucketSdk sdk) {
        return sdk.repository(WORKSPACE, NAME);
    }
}
