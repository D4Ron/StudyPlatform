package com.studyplatform.core.security;

/**
 * Checks that an ID token really came from Google and really names this application.
 *
 * <p>An interface, because the alternative is a test suite that either talks to Google
 * or does not test the sign-in path at all. The rules below are the entire security
 * boundary of Google sign-in, and they are exactly the kind of thing that is easy to get
 * subtly wrong and impossible to notice.
 */
public interface GoogleTokenVerifier {

    /**
     * What Google says about the person holding this token.
     *
     * @param subject Google's {@code sub} claim — stable for the life of the account and
     *                the only field safe to key a returning user on. Email can change.
     * @param emailVerified whether Google has confirmed the address. An unverified one
     *                      must never link to an existing account: anybody can put any
     *                      address on an unverified Google profile.
     */
    record GoogleIdentity(
            String subject,
            String email,
            boolean emailVerified,
            String firstName,
            String lastName) {
    }

    /**
     * @throws com.studyplatform.core.exception.ApiException if the signature, issuer,
     *         audience or expiry does not check out
     */
    GoogleIdentity verify(String idToken);

    /** False when no client id is configured, so the endpoint can say so plainly. */
    boolean isConfigured();
}
