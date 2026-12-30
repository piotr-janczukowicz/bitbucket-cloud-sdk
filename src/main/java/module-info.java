module io.github.piotr_janczukowicz.bitbucketcloudsdk {
    requires transitive io.github.piotr_janczukowicz.bitbucketcloudrestclient;
    requires common.http;
    requires transitive org.jspecify;

    exports io.github.piotr_janczukowicz.bitbucket.cloud.sdk;
    exports io.github.piotr_janczukowicz.bitbucket.cloud.sdk.account;
    exports io.github.piotr_janczukowicz.bitbucket.cloud.sdk.ci;
    exports io.github.piotr_janczukowicz.bitbucket.cloud.sdk.code;
    exports io.github.piotr_janczukowicz.bitbucket.cloud.sdk.deploykeys;
    exports io.github.piotr_janczukowicz.bitbucket.cloud.sdk.deployments;
    exports io.github.piotr_janczukowicz.bitbucket.cloud.sdk.members;
    exports io.github.piotr_janczukowicz.bitbucket.cloud.sdk.pulls;
    exports io.github.piotr_janczukowicz.bitbucket.cloud.sdk.reports;
    exports io.github.piotr_janczukowicz.bitbucket.cloud.sdk.rules;
    exports io.github.piotr_janczukowicz.bitbucket.cloud.sdk.runners;
    exports io.github.piotr_janczukowicz.bitbucket.cloud.sdk.snippets;
    exports io.github.piotr_janczukowicz.bitbucket.cloud.sdk.variables;
    exports io.github.piotr_janczukowicz.bitbucket.cloud.sdk.webhooks;
}
