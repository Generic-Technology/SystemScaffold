package com.company.system.application.factory;

import java.util.Map;

public interface SnapshotImport {
    Map<String, Object> preview(String source, String filename, byte[] bytes);
    Map<String, Object> commit(String source, String filename, byte[] bytes, String digest, String baseId);
}
