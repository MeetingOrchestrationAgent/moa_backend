package com.moa.backend.global.security.jwt;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JOSEObjectType;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.MACSigner;
import com.nimbusds.jose.crypto.MACVerifier;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.text.ParseException;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;
import java.util.Optional;

@Component
public class JwtProvider {

    private static final String ISSUER = "moa";
    private static final String AUDIENCE = "moa-api";
    private static final JOSEObjectType ACCESS_TOKEN = new JOSEObjectType("at+jwt");

    private final MACSigner signer;
    private final MACVerifier verifier;

    public JwtProvider(@Value("${jwt.secret}") String encodedSecret) {
        try {
            byte[] key = Base64.getDecoder().decode(encodedSecret);
            signer = new MACSigner(key);
            verifier = new MACVerifier(key);
        } catch (IllegalArgumentException | JOSEException exception) {
            throw new IllegalArgumentException("jwt.secret must be a Base64 key of at least 32 bytes");
        }
    }

    public String issueAccessToken(Long userId, Duration lifetime) {
        Instant now = Instant.now();
        JWTClaimsSet claims = new JWTClaimsSet.Builder()
                .issuer(ISSUER)
                .audience(AUDIENCE)
                .subject(userId.toString())
                .issueTime(Date.from(now))
                .expirationTime(Date.from(now.plus(lifetime)))
                .build();

        SignedJWT jwt = new SignedJWT(new JWSHeader.Builder(JWSAlgorithm.HS256).type(ACCESS_TOKEN).build(), claims);

        try {
            jwt.sign(signer);
            return jwt.serialize();
        } catch (JOSEException exception) {
            throw new IllegalStateException("MOA access token 생성 실패", exception);
        }
    }

    public Optional<Long> findUserId(String token) {
        if (token.isBlank() || token.length() > 4096) {
            return Optional.empty();
        }

        try {
            SignedJWT jwt = SignedJWT.parse(token);

            if (!JWSAlgorithm.HS256.equals(jwt.getHeader().getAlgorithm()) || !ACCESS_TOKEN.equals(jwt.getHeader().getType()) || !jwt.verify(verifier)) {
                return Optional.empty();
            }

            JWTClaimsSet claims = jwt.getJWTClaimsSet();
            Date now = new Date();

            if (!ISSUER.equals(claims.getIssuer()) || !claims.getAudience().contains(AUDIENCE)
                    || claims.getExpirationTime() == null || !now.before(claims.getExpirationTime())
                    || (claims.getNotBeforeTime() != null && now.before(claims.getNotBeforeTime()))) {
                return Optional.empty();
            }

            long userId = Long.parseLong(claims.getSubject());
            return userId > 0 ? Optional.of(userId) : Optional.empty();
        } catch (ParseException | JOSEException | IllegalArgumentException exception) {
            return Optional.empty();
        }
    }
}
