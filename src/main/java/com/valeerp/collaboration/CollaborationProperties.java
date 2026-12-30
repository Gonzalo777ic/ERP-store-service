package com.valeerp.collaboration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.util.unit.DataSize;

import java.util.List;

@ConfigurationProperties(prefix = "valeerp.collaboration")
public record CollaborationProperties(
        DataSize maxFileSize,
        List<String> allowedContentTypes,
        int maxCommentLength
) {
}
