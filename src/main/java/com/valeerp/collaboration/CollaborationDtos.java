package com.valeerp.collaboration;

import java.time.Instant;

public final class CollaborationDtos {

    private CollaborationDtos() {
    }

    public record CommentRequest(String text) {
    }

    public record CommentResponse(Long id, String text, String author, Instant createdAt) {
        static CommentResponse from(Comment comment) {
            return new CommentResponse(comment.getId(), comment.getText(), comment.getCreatedBy(),
                    comment.getCreatedAt());
        }
    }

    public record AttachmentResponse(Long id, String fileName, String contentType, long size, String uploadedBy,
                                     Instant uploadedAt) {
        static AttachmentResponse from(Attachment attachment) {
            return new AttachmentResponse(attachment.getId(), attachment.getFileName(),
                    attachment.getContentType(), attachment.getSize(), attachment.getCreatedBy(),
                    attachment.getCreatedAt());
        }
    }

    public record Download(String fileName, String contentType, byte[] data) {
    }
}
