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

import com.fasterxml.jackson.core.JsonGenerator;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializerProvider;
import com.fasterxml.jackson.databind.module.SimpleModule;
import com.fasterxml.jackson.databind.ser.std.StdSerializer;
import jakarta.ws.rs.ext.ContextResolver;
import java.io.IOException;
import java.time.LocalDate;

/**
 * The JSON mapper for resources that return objects rather than JSON text. It ignores JAXB annotations, which Jersey's
 * default mapper would apply, and keeps the format in which API clients already receive dates.
 */
class ApiObjectMapperResolver implements ContextResolver<ObjectMapper> {

    private final ObjectMapper mapper = new ObjectMapper()
            .registerModule(new SimpleModule().addSerializer(LocalDate.class, new LocalDatePropertiesSerializer()));

    @Override
    public ObjectMapper getContext(final Class<?> type) {
        return this.mapper;
    }

    /** Writes a date as an object with the getters of {@link LocalDate}, as Jackson did before it rejected the type. */
    private static final class LocalDatePropertiesSerializer extends StdSerializer<LocalDate> {

        private static final long serialVersionUID = 1L;

        LocalDatePropertiesSerializer() {
            super(LocalDate.class);
        }

        @Override
        public void serialize(final LocalDate date, final JsonGenerator json, final SerializerProvider provider) throws IOException {
            json.writeStartObject();
            json.writeNumberField("year", date.getYear());
            json.writeStringField("month", date.getMonth().name());
            json.writeNumberField("monthValue", date.getMonthValue());
            json.writeNumberField("dayOfMonth", date.getDayOfMonth());
            json.writeBooleanField("leapYear", date.isLeapYear());
            json.writeStringField("dayOfWeek", date.getDayOfWeek().name());
            json.writeNumberField("dayOfYear", date.getDayOfYear());
            json.writeStringField("era", date.getEra().toString());
            json.writeObjectFieldStart("chronology");
            json.writeStringField("id", date.getChronology().getId());
            json.writeStringField("calendarType", date.getChronology().getCalendarType());
            json.writeBooleanField("isoBased", true);
            json.writeEndObject();
            json.writeEndObject();
        }
    }
}
