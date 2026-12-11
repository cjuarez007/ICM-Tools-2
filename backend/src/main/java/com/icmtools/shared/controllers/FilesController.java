package com.icmtools.shared.controllers;


import com.icmtools.security.domain.entities.User;
import com.icmtools.shared.file.application.dto.FileOperationResponse;
import com.icmtools.shared.file.application.services.FileStorageService;
import com.icmtools.shared.file.application.services.FileUploadService;
import com.icmtools.shared.file.application.services.FileValidationService;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;

@RestController
@RequestMapping("/file")
public class FilesController {

    private final FileUploadService fileUploadService;
    private  final FileStorageService fileStorageService;
    private final FileValidationService fileValidationService;

    public FilesController(FileUploadService fileUploadService,
                           FileStorageService fileStorageService,
                           FileValidationService fileValidationService) {
        this.fileUploadService = fileUploadService;
        this.fileStorageService= fileStorageService;
        this.fileValidationService= fileValidationService;
    }

    @PostMapping(
            value = "/{pantalla}/uploadfile",
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE
    )
    public ResponseEntity<FileOperationResponse> uploadFile(
            @PathVariable String pantalla,
            @AuthenticationPrincipal User user,
            @RequestPart("file") MultipartFile file
    ) {
        FileOperationResponse response = fileUploadService.upload(
                file,
                user.email(),
                pantalla
        );

        return ResponseEntity.ok(response);
    }

    @PostMapping("/{pantalla}/checkexists")
    public ResponseEntity<FileOperationResponse> checkExists(
            @PathVariable String pantalla,
            @AuthenticationPrincipal User user) throws IOException {
        FileOperationResponse response = fileStorageService.checkExists(
                pantalla,
                user.email()
        );
        return ResponseEntity.ok(response);

    }

    @PostMapping("/{pantalla}/validate")
    public ResponseEntity<FileOperationResponse> insertData(
            @PathVariable String pantalla,
            @RequestParam(required = false) String sociedad,
            @RequestParam(required = false) String divisionPersonal,
            @AuthenticationPrincipal User user) throws Exception {
        FileOperationResponse response = fileValidationService.validateFile(
                pantalla,
                user,
                sociedad,
                divisionPersonal
        );

        return ResponseEntity.ok(response);

    }

}