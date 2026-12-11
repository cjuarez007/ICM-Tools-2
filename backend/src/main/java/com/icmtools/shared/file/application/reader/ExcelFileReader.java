package com.icmtools.shared.file.application.reader;

import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

@Component
public class ExcelFileReader implements FileContentReader {

    @Override
    public List<Object[]> read(Path file) throws IOException {

        try (InputStream input = Files.newInputStream(file);
             Workbook workbook = WorkbookFactory.create(input)) {

            Sheet sheet = workbook.getSheetAt(0);
            DataFormatter formatter = new DataFormatter();

            int maxColumns = 0;

            for (Row row : sheet) {
                if (row.getLastCellNum() > maxColumns) {
                    maxColumns = row.getLastCellNum();
                }
            }

            List<Object[]> result = new ArrayList<>();

            for (Row row : sheet) {

                Object[] values = new Object[maxColumns];
                boolean emptyRow = true;

                for (int column = 0; column < maxColumns; column++) {

                    String value = formatter.formatCellValue(
                            row.getCell(column)
                    );

                    values[column] = value.isEmpty() ? null : value;

                    if (!value.isBlank()) {
                        emptyRow = false;
                    }
                }

                if (!emptyRow) {
                    result.add(values);
                }
            }

            return result.isEmpty() ? null : result;
        }
    }
}