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

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.WebApplicationException;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.ext.ExceptionMapper;
import jakarta.ws.rs.ext.Provider;
import java.io.IOException;
import java.lang.annotation.Annotation;
import java.util.List;
import org.glassfish.jersey.jackson.JacksonFeature;
import org.glassfish.jersey.media.multipart.MultiPartFeature;
import org.glassfish.jersey.server.ResourceConfig;
import org.glassfish.jersey.server.ServerProperties;
import org.glassfish.jersey.servlet.ServletContainer;
import org.springframework.boot.web.servlet.ServletRegistrationBean;
import org.springframework.context.ApplicationContext;
import org.springframework.util.ClassUtils;

/**
 * Serves the REST API: every Spring bean that is a JAX-RS resource or provider. Classes whose profile is off have no
 * bean, so they aren't served.
 */
class FineractJerseyConfig extends ResourceConfig {

    FineractJerseyConfig(final ApplicationContext context) {
        property("contextConfig", context);
        property(ServerProperties.WADL_FEATURE_DISABLE, true);
        // An unknown path answers with an empty 404 instead of Spring Boot's error page
        property(ServerProperties.RESPONSE_SET_STATUS_OVER_SEND_ERROR, true);
        register(JacksonFeature.withoutExceptionMappers());
        register(new ApiObjectMapperResolver());
        register(MultiPartFeature.class);
        register(UnmappedExceptionMapper.class);
        for (final Class<? extends Annotation> annotation : List.of(Path.class, Provider.class)) {
            for (final String bean : context.getBeanNamesForAnnotation(annotation)) {
                register(ClassUtils.getUserClass(context.getType(bean)));
            }
        }
    }

    ServletRegistrationBean<ServletContainer> servlet() {
        final ServletRegistrationBean<ServletContainer> registration = new ServletRegistrationBean<>(new RethrowingServletContainer(this),
                "/api/v1/*");
        registration.setName("jersey-servlet");
        registration.setLoadOnStartup(1);
        return registration;
    }

    /**
     * Hands an exception that has no mapper to {@link RethrowingServletContainer}. Jersey itself would answer with the
     * exception's message, which can leak internals, and hide the exception from Spring Security and the server's log.
     */
    static class UnmappedExceptionMapper implements ExceptionMapper<Throwable> {

        @Context
        private HttpServletRequest request;

        @Override
        public Response toResponse(final Throwable exception) {
            if (exception instanceof WebApplicationException webApplicationException) {
                return webApplicationException.getResponse();
            }
            this.request.setAttribute(UnmappedExceptionMapper.class.getName(), exception);
            return Response.serverError().build();
        }
    }

    static class RethrowingServletContainer extends ServletContainer {

        private static final long serialVersionUID = 1L;

        RethrowingServletContainer(final ResourceConfig config) {
            super(config);
        }

        @Override
        protected void service(final HttpServletRequest request, final HttpServletResponse response) throws ServletException, IOException {
            super.service(request, response);
            final Object exception = request.getAttribute(UnmappedExceptionMapper.class.getName());
            if (exception != null) {
                request.removeAttribute(UnmappedExceptionMapper.class.getName());
                if (exception instanceof RuntimeException runtimeException) {
                    throw runtimeException;
                }
                throw new ServletException((Throwable) exception);
            }
        }
    }
}
