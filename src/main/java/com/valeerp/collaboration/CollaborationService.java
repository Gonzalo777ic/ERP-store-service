package com.valeerp.collaboration;

import com.valeerp.accounting.InvoiceDocumentRepository;
import com.valeerp.collaboration.CollaborationDtos.AttachmentResponse;
import com.valeerp.collaboration.CollaborationDtos.CommentResponse;
import com.valeerp.collaboration.CollaborationDtos.Download;
import com.valeerp.kernel.Actors;
import com.valeerp.kernel.TimeProvider;
import com.valeerp.kernel.access.PermissionGuard;
import com.valeerp.kernel.access.WritePermission;
import com.valeerp.kernel.error.ApiProblemException;
import com.valeerp.kernel.error.ErrorCode;
import com.valeerp.sales.SaleOrderRepository;
import com.valeerp.store.service.repository.SaleRepository;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@EnableConfigurationProperties(CollaborationProperties.class)
public class CollaborationService {

    private static final String DEFAULT_FILE_NAME = "adjunto";

    private final CommentRepository comments;
    private final AttachmentRepository attachments;
    private final AttachmentStorage storage;
    private final SaleRepository sales;
    private final SaleOrderRepository orders;
    private final InvoiceDocumentRepository invoices;
    private final PermissionGuard permissions;
    private final CollaborationProperties properties;
    private final Set<String> allowedTypes;
    private final TimeProvider time;

    public CollaborationService(CommentRepository comments, AttachmentRepository attachments,
                                AttachmentStorage storage, SaleRepository sales, SaleOrderRepository orders,
                                InvoiceDocumentRepository invoices, PermissionGuard permissions,
                                CollaborationProperties properties, TimeProvider time) {
        this.comments = comments;
        this.attachments = attachments;
        this.storage = storage;
        this.sales = sales;
        this.orders = orders;
        this.invoices = invoices;
        this.permissions = permissions;
        this.properties = properties;
        this.allowedTypes = properties.allowedContentTypes().stream()
                .map(CollaborationService::normalizeType).collect(Collectors.toUnmodifiableSet());
        this.time = time;
    }

    @Transactional(readOnly = true)
    public List<CommentResponse> comments(CollaborationTarget type, Long entityId) {
        requireTarget(type, entityId, type.read());
        return comments.findByEntityTypeAndEntityIdOrderByCreatedAtAscIdAsc(type, entityId).stream()
                .map(CommentResponse::from).toList();
    }

    @Transactional
    public CommentResponse comment(CollaborationTarget type, Long entityId, String text) {
        requireTarget(type, entityId, type.create());
        return CommentResponse.from(comments.saveAndFlush(
                Comment.write(type, entityId, text, properties.maxCommentLength())));
    }

    @Transactional
    public void retireComment(Long id) {
        Comment comment = comments.findById(id)
                .orElseThrow(() -> ApiProblemException.notFound("Comentario no encontrado"));
        permissions.require(comment.getEntityType().unlink());
        comment.retire(Actors.currentActor(), time.now());
        comments.save(comment);
    }

    @Transactional(readOnly = true)
    public List<AttachmentResponse> attachments(CollaborationTarget type, Long entityId) {
        requireTarget(type, entityId, type.read());
        return attachments.findByEntityTypeAndEntityIdOrderByCreatedAtDescIdDesc(type, entityId).stream()
                .map(AttachmentResponse::from).toList();
    }

    @Transactional
    public AttachmentResponse attach(CollaborationTarget type, Long entityId, MultipartFile file) {
        requireTarget(type, entityId, type.create());
        if (file == null || file.isEmpty()) {
            throw ApiProblemException.invalid("El archivo está vacío");
        }
        if (file.getSize() > properties.maxFileSize().toBytes()) {
            throw new ApiProblemException(ErrorCode.PAYLOAD_TOO_LARGE,
                    "El archivo supera el tamaño máximo de " + properties.maxFileSize().toKilobytes() + " KB");
        }
        String contentType = normalizeType(file.getContentType());
        if (!allowedTypes.contains(contentType)) {
            throw new ApiProblemException(ErrorCode.UNSUPPORTED_MEDIA_TYPE,
                    "Tipo de archivo no permitido: " + contentType);
        }
        byte[] data;
        try {
            data = file.getBytes();
        } catch (IOException ex) {
            throw ApiProblemException.invalid("No se pudo leer el archivo");
        }
        Attachment saved = attachments.saveAndFlush(Attachment.of(type, entityId,
                fileName(file.getOriginalFilename()), contentType, data.length));
        storage.store(saved.getId(), data);
        return AttachmentResponse.from(saved);
    }

    @Transactional(readOnly = true)
    public Download download(Long id) {
        Attachment attachment = requireAttachment(id);
        permissions.require(attachment.getEntityType().read());
        return new Download(attachment.getFileName(), attachment.getContentType(), storage.load(id));
    }

    @Transactional
    public void retireAttachment(Long id) {
        Attachment attachment = requireAttachment(id);
        permissions.require(attachment.getEntityType().unlink());
        attachment.retire(Actors.currentActor(), time.now());
        attachments.save(attachment);
    }

    private Attachment requireAttachment(Long id) {
        return attachments.findById(id).orElseThrow(() -> ApiProblemException.notFound("Adjunto no encontrado"));
    }

    private void requireTarget(CollaborationTarget type, Long entityId, WritePermission permission) {
        permissions.require(permission);
        boolean exists = switch (type) {
            case SALE -> sales.existsById(entityId);
            case SALE_ORDER -> orders.existsById(entityId);
            case INVOICE -> invoices.existsById(entityId);
        };
        if (!exists) {
            throw ApiProblemException.notFound("Documento no encontrado");
        }
    }

    private static String normalizeType(String raw) {
        if (raw == null) {
            return "";
        }
        int params = raw.indexOf(';');
        return (params < 0 ? raw : raw.substring(0, params)).trim().toLowerCase(Locale.ROOT);
    }

    private static String fileName(String raw) {
        if (raw == null) {
            return DEFAULT_FILE_NAME;
        }
        String name = raw.replace('\\', '/');
        name = name.substring(name.lastIndexOf('/') + 1).replaceAll("\\p{Cntrl}", "").trim();
        if (name.isEmpty()) {
            return DEFAULT_FILE_NAME;
        }
        return name.length() > Attachment.FILE_NAME_MAX
                ? name.substring(name.length() - Attachment.FILE_NAME_MAX) : name;
    }
}
