package com.sdui.platform.upload;

import com.fasterxml.jackson.databind.node.ObjectNode;
import com.sdui.platform.api.ApiException;
import com.sdui.platform.config.SduiProperties;
import com.sdui.platform.json.Jn;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

/**
 * Checks uploaded documents and hands them to a DocumentStore (S4: local disk today, replaceable).
 * The file type is detected from the file's first bytes. The client's Content-Type header is ignored.
 * Not included: a malware scan. Add one before accepting real documents.
 */
@Service
public class UploadService {

    private static final Pattern ID = Pattern.compile("^[0-9a-fA-F-]{36}$");

    private final DocumentStore documents;
    private final long maxBytes;
    private final Set<String> allowed;

    @Autowired
    public UploadService(SduiProperties props, DocumentStore documents) {
        this.documents = documents;
        this.maxBytes = props.uploads().maxBytes();
        this.allowed = new HashSet<>(props.uploads().allowedTypes());
    }

    /** Local disk store (tests and callers that build the service by hand). */
    public UploadService(SduiProperties props) {
        this(props, new LocalDiskDocumentStore(props));
    }

    public ObjectNode store(String journeyId, MultipartFile file, String documentType) {
        if (file == null || file.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "EMPTY_FILE", "The file is empty.");
        }
        if (file.getSize() > maxBytes) {
            throw new ApiException(HttpStatus.PAYLOAD_TOO_LARGE, "FILE_TOO_LARGE", "The file is too large.");
        }
        try {
            byte[] bytes = file.getBytes();
            String type = sniff(bytes);
            if (type == null || !allowed.contains(type)) {
                throw new ApiException(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "FILE_TYPE_NOT_ALLOWED", "This file type is not allowed.");
            }
            String id = UUID.randomUUID().toString();
            ObjectNode meta = Jn.MAPPER.createObjectNode()
                    .put("id", id)
                    .put("name", safeName(file.getOriginalFilename()))
                    .put("size", (long) bytes.length)
                    .put("type", type)
                    .put("documentType", documentType == null ? "" : documentType.replaceAll("[^A-Za-z0-9_-]", "").toUpperCase());
            try {
                documents.put(journeyId, id, bytes, meta);
            } catch (IllegalArgumentException e) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "BAD_PATH", "Invalid journey.");
            }
            return meta;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** Returns the stored metadata, or null when this journey never uploaded a file with that id. */
    public ObjectNode find(String journeyId, String fileId) {
        if (journeyId == null || fileId == null || !ID.matcher(journeyId).matches() || !ID.matcher(fileId).matches()) {
            return null;
        }
        return documents.findMeta(journeyId, fileId);
    }

    private static String sniff(byte[] b) {
        if (b.length >= 4 && b[0] == '%' && b[1] == 'P' && b[2] == 'D' && b[3] == 'F') {
            return "application/pdf";
        }
        if (b.length >= 8 && (b[0] & 0xFF) == 0x89 && b[1] == 'P' && b[2] == 'N' && b[3] == 'G') {
            return "image/png";
        }
        if (b.length >= 3 && (b[0] & 0xFF) == 0xFF && (b[1] & 0xFF) == 0xD8 && (b[2] & 0xFF) == 0xFF) {
            return "image/jpeg";
        }
        return null;
    }

    private static String safeName(String original) {
        if (original == null || original.isBlank()) {
            return "document";
        }
        String name = original.substring(Math.max(original.lastIndexOf('/'), original.lastIndexOf('\\')) + 1);
        name = name.replaceAll("[^A-Za-z0-9._ -]", "_");
        return name.isBlank() ? "document" : name.substring(0, Math.min(name.length(), 100));
    }
}
