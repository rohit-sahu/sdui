package com.sdui.platform.upload;

import com.fasterxml.jackson.databind.node.ObjectNode;
import com.sdui.platform.config.SduiProperties;
import com.sdui.platform.integration.PlaceholderAdapter;
import com.sdui.platform.json.Jn;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Pattern;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/** D-2 D: files on local disk, one folder per journey. No encryption, no malware scan, not shared between instances. */
@Component
@ConditionalOnProperty(name = "sdui.documents.store", havingValue = "local", matchIfMissing = true)
public class LocalDiskDocumentStore implements DocumentStore, PlaceholderAdapter {

    private static final Pattern ID = Pattern.compile("^[0-9a-fA-F-]{36}$");

    private final Path root;

    public LocalDiskDocumentStore(SduiProperties props) {
        this.root = Path.of(props.uploads().dir()).toAbsolutePath().normalize();
    }

    @Override
    public void put(String journeyId, String fileId, byte[] content, ObjectNode meta) {
        if (journeyId == null || fileId == null || !ID.matcher(journeyId).matches() || !ID.matcher(fileId).matches()) {
            throw new IllegalArgumentException("Invalid journey or file id");
        }
        Path dir = root.resolve(journeyId).normalize();
        if (!dir.startsWith(root)) {
            throw new IllegalArgumentException("Invalid journey id");
        }
        try {
            Files.createDirectories(dir);
            Files.write(dir.resolve(fileId), content);
            Files.writeString(dir.resolve(fileId + ".json"), meta.toString(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @Override
    public ObjectNode findMeta(String journeyId, String fileId) {
        if (journeyId == null || fileId == null || !ID.matcher(journeyId).matches() || !ID.matcher(fileId).matches()) {
            return null;
        }
        Path meta = root.resolve(journeyId).resolve(fileId + ".json").normalize();
        if (!meta.startsWith(root) || !Files.isRegularFile(meta)) {
            return null;
        }
        try {
            return (ObjectNode) Jn.MAPPER.readTree(meta.toFile());
        } catch (IOException | ClassCastException e) {
            return null;
        }
    }

    @Override
    public String describe() {
        return "documents: local disk (" + root + ")";
    }
}
