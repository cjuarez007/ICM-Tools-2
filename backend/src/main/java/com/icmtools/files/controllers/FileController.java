package com.icmtools.files.controllers;

import com.icmtools.files.application.dto.CheckFileRequest;
import com.icmtools.files.application.dto.DeleteFileRequest;
import com.icmtools.files.application.dto.ValidateFileRequest;
import com.icmtools.files.application.services.FileService;

import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

@RestController
@RequestMapping({"/files", "/api/files"})
public class FileController {

    private final FileService fileService;

    public FileController(FileService fileService) {
        this.fileService = fileService;
    }

    @PostMapping("/upload")
    public Map<String, Object> upload(@RequestPart("file") MultipartFile file,
                                      @RequestParam("fileType") String fileType) throws IOException {
        return fileService.upload(file, fileType);
    }

    @PostMapping("/validate")
    public Map<String, Object> validate(@RequestBody ValidateFileRequest request) throws IOException {
        return fileService.validate(request);
    }

    @PostMapping("/checkexists")
    public Map<String, Object> checkExists(@RequestBody CheckFileRequest request) throws IOException {
        return fileService.checkExists(request);
    }

    @GetMapping("/download")
    public ResponseEntity<Resource> download(@RequestParam String filename) throws IOException {
        Path file = fileService.findDownload(filename);
        if (file == null) {
            return ResponseEntity.notFound().build();
        }

        ByteArrayResource resource = new ByteArrayResource(Files.readAllBytes(file));
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"" + file.getFileName() + "\"")
                .contentType(MediaType.APPLICATION_OCTET_STREAM)
                .body(resource);
    }

    @DeleteMapping("/delete")
    public Map<String, Object> delete(@RequestBody DeleteFileRequest request) throws IOException {
        return fileService.delete(request);
    }

    @DeleteMapping("/deleteall")
    public Map<String, Object> deleteAll(@RequestBody DeleteFileRequest request) throws IOException {
        return fileService.deleteAll(request);
    }
}
