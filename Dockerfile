# Licensed to the Apache Software Foundation (ASF) under one
# or more contributor license agreements. See the NOTICE file
# distributed with this work for additional information
# regarding copyright ownership. The ASF licenses this file
# to you under the Apache License, Version 2.0 (the
# "License"); you may not use this file except in compliance
# with the License. You may obtain a copy of the License at
#
# http://www.apache.org/licenses/LICENSE-2.0
#
# Unless required by applicable law or agreed to in writing,
# software distributed under the License is distributed on an
# "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
# KIND, either express or implied. See the License for the
# specific language governing permissions and limitations
# under the License.
#
FROM --platform=$BUILDPLATFORM eclipse-temurin:21-jdk AS builder

COPY . fineract
WORKDIR /fineract

RUN ./gradlew -Psecurity=auth0 --no-daemon -q -x rat -x compileTestJava -x processTestResources -x testClasses -x spotlessJavaCheck -x spotlessJava bootJar

# =========================================

FROM gcr.io/distroless/java21-debian13 AS fineract

COPY --from=builder /fineract/fineract-provider/build/libs /app

#pentaho copy
COPY --from=builder /fineract/fineract-provider/src/main/pentahoReports/*.properties /root/.mifosx/pentahoReports/
COPY --from=builder /fineract/fineract-provider/src/main/pentahoReports/*.prpt /root/.mifosx/pentahoReports/

ENV DRIVERCLASS_NAME=com.mysql.cj.jdbc.Driver
ENV PROTOCOL=jdbc
ENV SUB_PROTOCOL=mysql
ENV fineract_tenants_uid=admin
ENV FINERACT_DEFAULT_TENANTDB_PORT=3306
ENV fineract_tenants_driver=com.mysql.jdbc.Driver
ENV TZ="UTC"

# The deployment sets the Auth0 tenant: FINERACT_SECURITY_AUTH0_DOMAIN, FINERACT_SECURITY_AUTH0_ISSUER_URI
# and FINERACT_SECURITY_AUTH0_AUDIENCE. Fineract doesn't start without them.

WORKDIR /app

ENTRYPOINT ["java", "-Dloader.path=/app/libs/", "-jar", "/app/fineract-provider.jar"]
