package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.wire;

import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.BitbucketSdk;

@FunctionalInterface
public interface WireAction {

    void run(BitbucketSdk sdk) throws Exception;
}
