/**
 * Licensed to the Apache Software Foundation (ASF) under one
 * or more contributor license agreements. See the NOTICE file
 * distributed with this work for additional information
 * regarding copyright ownership. The ASF licenses this file
 * to you under the Apache License, Version 2.0 (the
 * "License"); you may not use this file except in compliance
 * with the License. You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing,
 * software distributed under the License is distributed on an
 * "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
 * KIND, either express or implied. See the License for the
 * specific language governing permissions and limitations
 * under the License.
 */
package org.apache.fineract.infrastructure.core.boot;

import org.apache.fineract.infrastructure.core.filters.ResponseCorsFilter;
import org.apache.fineract.infrastructure.security.filter.TenantAwareBasicAuthenticationFilter;
import org.apache.fineract.infrastructure.security.filter.TwoFactorAuthenticationFilter;
import org.glassfish.jersey.servlet.ServletContainer;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.boot.web.servlet.ServletRegistrationBean;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authorization.AuthenticatedAuthorizationManager;
import org.springframework.security.authorization.AuthorityAuthorizationManager;
import org.springframework.security.authorization.AuthorizationManagers;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.www.BasicAuthenticationFilter;
import org.springframework.security.web.context.SecurityContextHolderFilter;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;

/**
 * This Configuration replaces what formerly was in web.xml.
 *
 * @see <a href=
 *      "http://docs.spring.io/spring-boot/docs/current/reference/htmlsingle/#howto-convert-an-existing-application-to-spring-boot">#howto-convert-an-existing-application-to-spring-boot</a>
 */
@Configuration
@EnableMethodSecurity
@Profile("basicauth")
public class WebXmlConfiguration {

    @Autowired
    private TenantAwareBasicAuthenticationFilter basicAuthenticationProcessingFilter;

    @Bean
    public ServletRegistrationBean<ServletContainer> jersey(final ApplicationContext context) {
        final FineractJerseyConfig config = new FineractJerseyConfig(context);
        config.register(ResponseCorsFilter.class);
        return config.servlet();
    }

    /**
     * Everything under /api/ needs HTTPS and, where two-factor authentication is on, the second factor too.
     */
    @Bean
    public SecurityFilterChain filterChain(final HttpSecurity http, final AuthenticationManager authenticationManager,
            final AuthenticationEntryPoint basicAuthenticationEntryPoint, final TwoFactorAuthenticationFilter twoFactorAuthFilter)
            throws Exception {
        final RequestMatcher echo = PathPatternRequestMatcher.withDefaults().matcher("/api/*/echo");
        http.securityMatcher("/api/**").authenticationManager(authenticationManager)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .csrf(AbstractHttpConfigurer::disable)
                .exceptionHandling(exceptions -> exceptions.authenticationEntryPoint(basicAuthenticationEntryPoint))
                .redirectToHttps(
                        https -> https.requestMatchers(request -> !echo.matches(request) && !"OPTIONS".equals(request.getMethod())))
                .authorizeHttpRequests(requests -> requests.requestMatchers("/api/*/echo").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/*/authentication", "/api/*/self/authentication", "/api/*/self/registration",
                                "/api/*/self/registration/user")
                        .permitAll().requestMatchers(HttpMethod.OPTIONS).permitAll()
                        .requestMatchers("/api/*/twofactor", "/api/*/twofactor/validate").fullyAuthenticated().anyRequest()
                        .access(AuthorizationManagers.allOf(AuthenticatedAuthorizationManager.fullyAuthenticated(),
                                AuthorityAuthorizationManager.hasAuthority("TWOFACTOR_AUTHENTICATED"))))
                .addFilterAfter(basicAuthenticationProcessingFilter, SecurityContextHolderFilter.class)
                .addFilterAfter(twoFactorAuthFilter, BasicAuthenticationFilter.class);
        return http.build();
    }

    @Bean
    public FilterRegistrationBean filterRegistrationBean() {
        FilterRegistrationBean<TenantAwareBasicAuthenticationFilter> filterRegistrationBean = new FilterRegistrationBean<TenantAwareBasicAuthenticationFilter>();
        filterRegistrationBean.setFilter(basicAuthenticationProcessingFilter);
        filterRegistrationBean.setEnabled(false);
        return filterRegistrationBean;
    }

}
