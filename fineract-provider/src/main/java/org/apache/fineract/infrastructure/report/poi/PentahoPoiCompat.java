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
package org.apache.fineract.infrastructure.report.poi;

import org.apache.poi.hssf.util.HSSFColor;
import org.apache.poi.hssf.util.HSSFColor.HSSFColorPredefined;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.Workbook;

/**
 * The POI 3 methods and colors that Pentaho 9.0's Excel export uses and POI 5 no longer has. The build's
 * AdaptPentahoToPoi task points Pentaho's classes here, so nothing in this code base calls it.
 */
public final class PentahoPoiCompat {

    private static final int POI3_CELL_TYPE_BLANK = 3;

    private PentahoPoiCompat() {}

    public static short getNumberOfFonts(final Workbook workbook) {
        return (short) workbook.getNumberOfFonts();
    }

    public static Font getFontAt(final Workbook workbook, final short index) {
        return workbook.getFontAt(index);
    }

    public static short getFontIndex(final CellStyle style) {
        return (short) style.getFontIndex();
    }

    public static short getIndex(final Font font) {
        return (short) font.getIndex();
    }

    public static void setCellType(final Cell cell, final int type) {
        if (type == POI3_CELL_TYPE_BLANK) {
            cell.setBlank();
        } else {
            throw new IllegalArgumentException("Pentaho only ever blanks a cell, but asked for type " + type);
        }
    }

    public static final class Automatic {

        public static final short index = HSSFColorPredefined.AUTOMATIC.getIndex();

        private Automatic() {}
    }

    public static final class Black {

        public static final short index = HSSFColorPredefined.BLACK.getIndex();

        private Black() {}
    }

    public static final class Tan extends HSSFColor {

        public static final short index = HSSFColorPredefined.TAN.getIndex();
        public static final String hexString = HSSFColorPredefined.TAN.getHexString();

        public Tan() {
            super(index, -1, 0xFFCC99);
        }
    }
}
