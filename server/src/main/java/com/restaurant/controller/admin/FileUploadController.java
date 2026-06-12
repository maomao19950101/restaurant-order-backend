package com.restaurant.controller.admin;

import com.restaurant.common.BusinessException;
import com.restaurant.common.Result;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.*;

/**
 * 文件上传控制器
 */
@RestController
@RequestMapping("/api/admin")
public class FileUploadController {

    @Value("${restaurant.upload-dir:./uploads}")
    private String uploadDir;

    @Value("${restaurant.base-url:http://localhost:8090}")
    private String baseUrl;

    /**
     * 上传图片
     */
    @PostMapping("/upload")
    public Result<?> uploadImage(@RequestParam("file") MultipartFile file) {
        if (file.isEmpty()) {
            throw new BusinessException("请选择要上传的文件");
        }

        // 验证文件类型
        String contentType = file.getContentType();
        if (contentType == null || !isAllowedContentType(contentType)) {
            throw new BusinessException("只支持 jpg、png、gif、webp 格式的图片");
        }

        // 验证文件大小（最大5MB）
        if (file.getSize() > 5 * 1024 * 1024) {
            throw new BusinessException("文件大小不能超过5MB");
        }

        try {
            // 创建上传目录
            Path uploadPath = Paths.get(uploadDir);
            if (!Files.exists(uploadPath)) {
                Files.createDirectories(uploadPath);
            }

            // 生成唯一文件名
            String originalFilename = file.getOriginalFilename();
            String extension = "";
            if (originalFilename != null && originalFilename.contains(".")) {
                extension = originalFilename.substring(originalFilename.lastIndexOf("."));
            }
            String filename = UUID.randomUUID().toString() + extension;

            // 保存文件
            Path filePath = uploadPath.resolve(filename);
            file.transferTo(filePath.toFile());

            // 返回访问URL
            String url = baseUrl + "/uploads/" + filename;

            Map<String, Object> result = new LinkedHashMap<>();
            result.put("url", url);
            result.put("filename", filename);
            result.put("originalFilename", originalFilename);
            result.put("size", file.getSize());

            return Result.ok(result);
        } catch (IOException e) {
            throw new BusinessException("文件上传失败: " + e.getMessage());
        }
    }

    /**
     * 批量上传图片
     */
    @PostMapping("/upload/batch")
    public Result<?> uploadImages(@RequestParam("files") MultipartFile[] files) {
        if (files == null || files.length == 0) {
            throw new BusinessException("请选择要上传的文件");
        }

        if (files.length > 10) {
            throw new BusinessException("一次最多上传10个文件");
        }

        List<Map<String, Object>> results = new ArrayList<>();
        for (MultipartFile file : files) {
            Result<?> result = uploadImage(file);
            if (result.getCode() == 200) {
                @SuppressWarnings("unchecked")
                Map<String, Object> data = (Map<String, Object>) result.getData();
                results.add(data);
            }
        }

        return Result.ok(results);
    }

    /**
     * 删除图片
     */
    @DeleteMapping("/upload/{filename}")
    public Result<?> deleteImage(@PathVariable String filename) {
        try {
            Path filePath = Paths.get(uploadDir).resolve(filename);
            File file = filePath.toFile();
            if (file.exists()) {
                file.delete();
                return Result.ok("删除成功");
            } else {
                throw new BusinessException("文件不存在");
            }
        } catch (Exception e) {
            throw new BusinessException("删除失败: " + e.getMessage());
        }
    }

    private boolean isAllowedContentType(String contentType) {
        return contentType.equals("image/jpeg") ||
               contentType.equals("image/png") ||
               contentType.equals("image/gif") ||
               contentType.equals("image/webp");
    }
}
