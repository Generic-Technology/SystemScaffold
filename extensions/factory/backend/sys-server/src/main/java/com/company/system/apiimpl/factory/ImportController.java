package com.company.system.apiimpl.factory;

import com.company.system.apiimpl.web.ApiEnvelope;
import com.company.system.apiimpl.web.RequiresPermission;
import com.company.system.application.exception.InvalidInputException;
import com.company.system.application.factory.SnapshotImport;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.Map;

@RestController
@RequiresPermission("factory.import")
@RequestMapping("/api/factory/import")
public class ImportController {
    private final SnapshotImport snapshots;

    public ImportController(SnapshotImport snapshots) { this.snapshots = snapshots; }

    private static byte[] contents(MultipartFile file) {
        if (file == null || file.isEmpty() || file.getSize() > 2 * 1024 * 1024)
            throw new InvalidInputException("请上传不超过 2 MB 的 CSV 或 XLSX 文件");
        try {
            return file.getBytes();
        } catch (IOException failure) {
            throw new InvalidInputException("文件读取失败");
        }
    }

    @PostMapping("/preview")
    public ApiEnvelope<Map<String, Object>> preview(@RequestParam(name = "source", required = false) String source,
                                                    @RequestParam(name = "file", required = false) MultipartFile file) {
        var bytes = contents(file);
        return ApiEnvelope.ok(snapshots.preview(source, file.getOriginalFilename(), bytes));
    }

    @PostMapping("/commit")
    public ApiEnvelope<Map<String, Object>> commit(@RequestParam(name = "source", required = false) String source,
                                                   @RequestParam(name = "file", required = false) MultipartFile file,
                                                   @RequestParam(name = "digest", required = false) String digest,
                                                   @RequestParam(name = "baseId", required = false) String baseId) {
        var bytes = contents(file);
        return ApiEnvelope.ok(snapshots.commit(source, file.getOriginalFilename(), bytes, digest, baseId));
    }
}
