package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.smoke;

import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.util.Locale;
import java.util.Map;

/**
 * The account and the repository of the live tests, read from {@code SMOKE_BITBUCKET_EMAIL},
 * {@code SMOKE_BITBUCKET_TOKEN} and {@code SMOKE_BITBUCKET_REPO} ({@code workspace/repository}). A repository is
 * accepted only when its own name contains {@code smoke}, because the tests write to it.
 */
final class SmokeSettings {

    static final String EMAIL = "SMOKE_BITBUCKET_EMAIL";
    static final String TOKEN = "SMOKE_BITBUCKET_TOKEN";
    static final String REPOSITORY = "SMOKE_BITBUCKET_REPO";

    private final String email;
    private final String token;
    private final String workspace;
    private final String repository;

    private SmokeSettings(final String email, final String token, final String workspace, final String repository) {
        this.email = email;
        this.token = token;
        this.workspace = workspace;
        this.repository = repository;
    }

    static SmokeSettings of(final Map<String, String> env) {
        final String fullName = env.getOrDefault(REPOSITORY, "").strip();
        final String[] names = fullName.split("/", -1);
        final boolean isSandbox = names.length == 2
                && !names[0].isBlank()
                && names[1].toLowerCase(Locale.ROOT).contains("smoke");
        if (!fullName.isEmpty() && !isSandbox) {
            throw new IllegalStateException(
                    REPOSITORY + " must be workspace/repository with smoke in the name of the repository: " + fullName);
        }
        return new SmokeSettings(
                env.getOrDefault(EMAIL, "").strip(),
                env.getOrDefault(TOKEN, "").strip(),
                isSandbox ? names[0] : "",
                isSandbox ? names[1] : "");
    }

    boolean isConfigured() {
        return !email.isEmpty() && !token.isEmpty() && !repository.isEmpty();
    }

    void requireConfigured() {
        assumeTrue(isConfigured(), () -> EMAIL + ", " + TOKEN + " and " + REPOSITORY + " must be set");
    }

    String email() {
        return email;
    }

    String token() {
        return token;
    }

    String workspace() {
        return workspace;
    }

    String repository() {
        return repository;
    }

    @Override
    public String toString() {
        return "SmokeSettings[repository=" + workspace + "/" + repository + ", configured=" + isConfigured() + "]";
    }
}
