package com.icmtools.shared.file.application.importer;

import com.icmtools.security.domain.entities.User;
import com.icmtools.shared.file.application.dto.FileOperationResponse;

import java.util.List;

public interface FileImporter {

    String getOperation();

    FileOperationResponse importFile(
            List<Object[]> records,
            User user,
            String sociedad,
            String divisionPersonal
    );
}