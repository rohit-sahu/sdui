package com.sdui.platform.upload;

import com.fasterxml.jackson.databind.node.ObjectNode;

/** S4: where uploaded documents live. The type and size checks stay in UploadService. Add an object-storage adapter with a malware scan. */
public interface DocumentStore {

    void put(String journeyId, String fileId, byte[] content, ObjectNode meta);

    /** The stored metadata, or null when this journey has no such file. */
    ObjectNode findMeta(String journeyId, String fileId);
}
