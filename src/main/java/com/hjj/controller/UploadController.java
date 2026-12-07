package com.hjj.controller;

import cn.hutool.core.util.StrUtil;
import com.hjj.dto.Result;
import org.springframework.beans.factory.annotation.Value;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

@Slf4j
@RestController
@RequestMapping("upload")
public class UploadController {

    private static final long MAX_IMAGE_SIZE = 5L * 1024 * 1024;
    private static final Set<String> ALLOWED_EXTENSIONS = Set.of("jpg", "jpeg", "png", "webp", "gif");

    @Value("${app.upload.directory:./data/uploads}")
    private String uploadDirectory;

    @PostMapping("blog")
    public Result uploadImage(@RequestParam("file") MultipartFile image) {
        try {
            if (image == null || image.isEmpty()) {
                return Result.fail("请选择图片");
            }
            if (image.getSize() > MAX_IMAGE_SIZE) {
                return Result.fail("图片不能超过 5MB");
            }
            String originalFilename = image.getOriginalFilename();
            String fileName;
            try {
                fileName = createNewFileName(originalFilename);
            } catch (IllegalArgumentException e) {
                return Result.fail(e.getMessage());
            }
            Path baseDir = Path.of(uploadDirectory).toAbsolutePath().normalize();
            Path target = baseDir.resolve(fileName.substring(1)).normalize();
            if (!target.startsWith(baseDir)) {
                return Result.fail("错误的文件名称");
            }
            Files.createDirectories(target.getParent());
            image.transferTo(target);
            log.debug("文件上传成功，{}", fileName);
            return Result.ok(fileName);
        } catch (IOException e) {
            throw new RuntimeException("文件上传失败", e);
        }
    }

    private String createNewFileName(String originalFilename) {
        if (StrUtil.isBlank(originalFilename)) {
            throw new IllegalArgumentException("文件名称不能为空");
        }
        String suffix = StrUtil.subAfter(originalFilename, ".", true).toLowerCase(Locale.ROOT);
        if (!ALLOWED_EXTENSIONS.contains(suffix)) {
            throw new IllegalArgumentException("文件格式错误");
        }
        String name = UUID.randomUUID().toString();
        int hash = name.hashCode();
        int d1 = hash & 0xF;
        int d2 = (hash >> 4) & 0xF;
        return StrUtil.format("/blogs/{}/{}/{}.{}", d1, d2, name, suffix);
    }
}
