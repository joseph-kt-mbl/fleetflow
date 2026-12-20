package com.fleetflow.security;

import java.util.HashSet;
import java.util.Set;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.oauth2.server.resource.web.authentication.BearerTokenAuthenticationFilter;
import org.springframework.security.web.SecurityFilterChain;

import com.fleetflow.identity.AppUserRepository;
import com.fleetflow.identity.AuthSessionRepository;
import com.fleetflow.identity.MembershipRepository;
import com.fleetflow.identity.TenantRepository;
@Configuration
@EnableMethodSecurity
public class SecurityConfig {

    @Bean
    PasswordEncoder passwordEncoder() {
        return PasswordEncoderFactories.createDelegatingPasswordEncoder(); // bcrypt by default
    }

    @Bean
    JwtDecoder jwtDecoder(JwtProperties props) {
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withSecretKey(JwtService.key(props))
                .macAlgorithm(MacAlgorithm.HS256).build();
        OAuth2TokenValidator<Jwt> validator = JwtValidators.createDefaultWithIssuer(props.issuer());
        decoder.setJwtValidator(validator);
        return decoder;
    }

    @Bean
    @Order(1)
    SecurityFilterChain apiSecurityFilterChain(
            HttpSecurity http,
            AppUserRepository users,
            TenantRepository tenants,
            MembershipRepository memberships,
            AuthSessionRepository sessions
    ) throws Exception {

        http
            .securityMatcher("/api/**")
            .cors(Customizer.withDefaults())
            .csrf(AbstractHttpConfigurer::disable)
            .sessionManagement(s ->
                s.sessionCreationPolicy(SessionCreationPolicy.STATELESS)
            )
            .authorizeHttpRequests(a -> a
                .requestMatchers(
                    HttpMethod.POST,
                    "/api/v1/auth/register-company",
                    "/api/v1/auth/login",
                    "/api/v1/invitations/accept",
                    "/api/v1/invitations/decline",
                    "/api/v1/auth/forgot-password",
                    "/api/v1/auth/reset-password",
                    "/api/v1/auth/refresh",
                    "/api/v1/auth/logout",
                    "/api/v1/auth/verify-email",
                    "/api/v1/auth/resend-verification",
                            "/api/v1/auth/oauth/register-company",
                        "/api/v1/auth/oauth/exchange"
                ).permitAll().requestMatchers(
                        HttpMethod.GET,
                            "/api/v1/auth/oauth/registration-details"
                    ).permitAll()
                .anyRequest().authenticated()
            )
            .oauth2ResourceServer(o ->
                o.jwt(j -> j.jwtAuthenticationConverter(this::convert))
            )
            .addFilterAfter(
                new TenantAccessFilter(users, tenants, memberships, sessions),
                BearerTokenAuthenticationFilter.class
            );

        return http.build();
    }

    @Bean
    @Order(2)
    SecurityFilterChain browserSecurityFilterChain(
            HttpSecurity http,
            OAuthLoginSuccessHandler successHandler,
            OAuthLoginFailureHandler failureHandler,
            ClientRegistrationRepository registrations
    ) throws Exception {

        http
            .sessionManagement(s ->
                s.sessionCreationPolicy(SessionCreationPolicy.IF_REQUIRED)
            )
            .authorizeHttpRequests(a -> a
                .requestMatchers(
                    "/",
                    "/index.html",
                    "/error",
                    "/actuator/health/**",
                    "/actuator/info",
                    "/oauth2/**",
                    "/login/oauth2/**"
                ).permitAll()
                .anyRequest().authenticated()
            )
                .oauth2Login(o -> o
                        .authorizationEndpoint(a -> a
                                .authorizationRequestResolver(
                                        new GoogleOAuthAuthorizationRequestResolver(registrations)
                                )
                        )
                        .successHandler(successHandler)
                        .failureHandler(failureHandler)
                );
        return http.build();
    }


    private AbstractAuthenticationToken convert(Jwt jwt) {
        Set<GrantedAuthority> authorities = new HashSet<>();
        String role = jwt.getClaimAsString("role");
        if (role != null) {
            try {
                Role r = Role.valueOf(role);
                authorities.add(new SimpleGrantedAuthority("ROLE_" + r.name()));
                r.permissions().forEach(p -> authorities.add(new SimpleGrantedAuthority(p)));
            } catch (IllegalArgumentException ignored) {
                // unknown role claim -> no authorities
            }
        }
        if (Boolean.TRUE.equals(jwt.getClaimAsBoolean("platform"))) {
            authorities.add(new SimpleGrantedAuthority(Perm.PLATFORM_ADMIN));
        }
        return new JwtAuthenticationToken(jwt, authorities, jwt.getSubject());
    }
}
