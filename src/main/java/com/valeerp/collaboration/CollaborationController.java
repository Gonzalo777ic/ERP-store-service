package com.valeerp.collaboration;

import com.valeerp.collaboration.CollaborationDtos.AttachmentResponse;
import com.valeerp.collaboration.CollaborationDtos.CommentRequest;
import com.valeerp.collaboration.CollaborationDtos.CommentResponse;
import com.valeerp.collaboration.CollaborationDtos.Download;
import com.valeerp.kernel.access.RequiresPermission;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.nio.charset.StandardCharsets;
import java.util.List;

import static com.valeerp.kernel.access.WritePermission.ACCOUNTING_COLLABORATION_CREATE;
import static com.valeerp.kernel.access.WritePermission.ACCOUNTING_COLLABORATION_READ;
import static com.valeerp.kernel.access.WritePermission.ACCOUNTING_COLLABORATION_UNLINK;
import static com.valeerp.kernel.access.WritePermission.SALES_COLLABORATION_CREATE;
import static com.valeerp.kernel.access.WritePermission.SALES_COLLABORATION_READ;
import static com.valeerp.kernel.access.WritePermission.SALES_COLLABORATION_UNLINK;

@RestController
@RequestMapping("/api/collaboration")
public class CollaborationController {

    private final CollaborationService service;

    public CollaborationController(CollaborationService service) {
        this.service = service;
    }

    @RequiresPermission(value = SALES_COLLABORATION_READ, anyOf = ACCOUNTING_COLLABORATION_READ)
    @GetMapping("/{entityType}/{entityId}/comments")
    public List<CommentResponse> comments(@PathVariable String entityType, @PathVariable Long entityId) {
        return service.comments(CollaborationTarget.require(entityType), entityId);
    }

    @RequiresPermission(value = SALES_COLLABORATION_CREATE, anyOf = ACCOUNTING_COLLABORATION_CREATE)
    @PostMapping("/{entityType}/{entityId}/comments")
    @ResponseStatus(HttpStatus.CREATED)
    public CommentResponse comment(@PathVariable String entityType, @PathVariable Long entityId,
                                   @RequestBody CommentRequest request) {
        return service.comment(CollaborationTarget.require(entityType), entityId, request.text());
    }

    @RequiresPermission(value = SALES_COLLABORATION_UNLINK, anyOf = ACCOUNTING_COLLABORATION_UNLINK)
    @DeleteMapping("/comments/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void retireComment(@PathVariable Long id) {
        service.retireComment(id);
    }

    @RequiresPermission(value = SALES_COLLABORATION_READ, anyOf = ACCOUNTING_COLLABORATION_READ)
    @GetMapping("/{entityType}/{entityId}/attachments")
    public List<AttachmentResponse> attachments(@PathVariable String entityType, @PathVariable Long entityId) {
        return service.attachments(CollaborationTarget.require(entityType), entityId);
    }

    @RequiresPermission(value = SALES_COLLABORATION_CREATE, anyOf = ACCOUNTING_COLLABORATION_CREATE)
    @PostMapping(path = "/{entityType}/{entityId}/attachments", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public AttachmentResponse attach(@PathVariable String entityType, @PathVariable Long entityId,
                                     @RequestParam("file") MultipartFile file) {
        return service.attach(CollaborationTarget.require(entityType), entityId, file);
    }

    @RequiresPermission(value = SALES_COLLABORATION_READ, anyOf = ACCOUNTING_COLLABORATION_READ)
    @GetMapping("/attachments/{id}/content")
    public ResponseEntity<byte[]> download(@PathVariable Long id) {
        Download file = service.download(id);
        ContentDisposition disposition = ContentDisposition.attachment()
                .filename(file.fileName(), StandardCharsets.UTF_8).build();
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .contentType(MediaType.parseMediaType(file.contentType()))
                .contentLength(file.data().length)
                .body(file.data());
    }

    @RequiresPermission(value = SALES_COLLABORATION_UNLINK, anyOf = ACCOUNTING_COLLABORATION_UNLINK)
    @DeleteMapping("/attachments/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void retireAttachment(@PathVariable Long id) {
        service.retireAttachment(id);
    }
}
