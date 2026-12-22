/*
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
package org.apache.fineract.infrastructure.report.service;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import org.apache.poi.hssf.usermodel.HSSFWorkbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;
import org.pentaho.reporting.engine.classic.core.ClassicEngineBoot;
import org.pentaho.reporting.engine.classic.core.MasterReport;
import org.pentaho.reporting.engine.classic.core.elementfactory.LabelElementFactory;
import org.pentaho.reporting.engine.classic.core.modules.output.table.xls.ExcelReportUtil;

class PentahoExcelExportTest {

    @Test
    void exportsReportLabelToXlsAndXlsx() {
        ClassicEngineBoot.getInstance().start();
        final String label = "Report total";
        final LabelElementFactory labelFactory = new LabelElementFactory();
        labelFactory.setMinimumWidth(100f);
        labelFactory.setMinimumHeight(20f);
        labelFactory.setText(label);
        final MasterReport report = new MasterReport();
        report.getReportHeader().addElement(labelFactory.createElement());

        assertAll("Excel exports", () -> {
            final ByteArrayOutputStream output = new ByteArrayOutputStream();
            ExcelReportUtil.createXLS(report, output);
            try (HSSFWorkbook workbook = new HSSFWorkbook(new ByteArrayInputStream(output.toByteArray()))) {
                assertEquals(label, workbook.getSheetAt(0).getRow(0).getCell(0).getStringCellValue(), "XLS report label");
            }
        }, () -> {
            final ByteArrayOutputStream output = new ByteArrayOutputStream();
            ExcelReportUtil.createXLSX(report, output);
            try (XSSFWorkbook workbook = new XSSFWorkbook(new ByteArrayInputStream(output.toByteArray()))) {
                assertEquals(label, workbook.getSheetAt(0).getRow(0).getCell(0).getStringCellValue(), "XLSX report label");
            }
        });
    }
}
