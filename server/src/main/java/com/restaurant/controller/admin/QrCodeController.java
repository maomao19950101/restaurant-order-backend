package com.restaurant.controller.admin;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.WriterException;
import com.google.zxing.client.j2se.MatrixToImageWriter;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
import com.restaurant.common.BusinessException;
import com.restaurant.entity.DiningTable;
import com.restaurant.mapper.DiningTableMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

/**
 * 二维码生成控制器
 */
@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
public class QrCodeController {

    private final DiningTableMapper tableMapper;

    @Value("${restaurant.base-url:http://localhost:8090}")
    private String baseUrl;

    /**
     * 生成桌台二维码
     * 二维码内容为点餐页面URL，包含餐厅ID和桌台ID
     */
    @GetMapping("/table/{id}/qrcode")
    public ResponseEntity<byte[]> generateTableQrCode(
            @PathVariable Long id,
            @RequestParam(defaultValue = "300") int size) {

        DiningTable table = tableMapper.selectById(id);
        if (table == null) {
            throw new BusinessException("桌台不存在");
        }

        // 生成点餐页面URL
        String content = baseUrl + "/customer/?restaurantId=" + table.getRestaurantId() + "&tableId=" + table.getId();

        try {
            byte[] qrCodeImage = generateQrCodeImage(content, size);

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.IMAGE_PNG);
            headers.setContentLength(qrCodeImage.length);
            headers.setContentDispositionFormData("attachment", "table-" + table.getTableNo() + "-qrcode.png");

            return ResponseEntity.ok()
                    .headers(headers)
                    .body(qrCodeImage);
        } catch (WriterException | IOException e) {
            throw new BusinessException("二维码生成失败: " + e.getMessage());
        }
    }

    /**
     * 生成桌台二维码（返回Base64）
     */
    @GetMapping("/table/{id}/qrcode/base64")
    public Map<String, Object> generateTableQrCodeBase64(
            @PathVariable Long id,
            @RequestParam(defaultValue = "300") int size) {

        DiningTable table = tableMapper.selectById(id);
        if (table == null) {
            throw new BusinessException("桌台不存在");
        }

        // 生成点餐页面URL
        String content = baseUrl + "/customer/?restaurantId=" + table.getRestaurantId() + "&tableId=" + table.getId();

        try {
            byte[] qrCodeImage = generateQrCodeImage(content, size);
            String base64 = java.util.Base64.getEncoder().encodeToString(qrCodeImage);

            Map<String, Object> result = new HashMap<>();
            result.put("base64", "data:image/png;base64," + base64);
            result.put("tableNo", table.getTableNo());
            result.put("content", content);

            return result;
        } catch (WriterException | IOException e) {
            throw new BusinessException("二维码生成失败: " + e.getMessage());
        }
    }

    /**
     * 生成自定义内容的二维码
     */
    @PostMapping("/qrcode")
    public ResponseEntity<byte[]> generateCustomQrCode(
            @RequestBody Map<String, Object> request) {

        String content = (String) request.get("content");
        Integer size = (Integer) request.getOrDefault("size", 300);

        if (content == null || content.isEmpty()) {
            throw new BusinessException("二维码内容不能为空");
        }

        try {
            byte[] qrCodeImage = generateQrCodeImage(content, size);

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.IMAGE_PNG);
            headers.setContentLength(qrCodeImage.length);

            return ResponseEntity.ok()
                    .headers(headers)
                    .body(qrCodeImage);
        } catch (WriterException | IOException e) {
            throw new BusinessException("二维码生成失败: " + e.getMessage());
        }
    }

    /**
     * 生成二维码图片字节数组
     */
    private byte[] generateQrCodeImage(String content, int size) throws WriterException, IOException {
        QRCodeWriter qrCodeWriter = new QRCodeWriter();

        Map<EncodeHintType, Object> hints = new HashMap<>();
        hints.put(EncodeHintType.CHARACTER_SET, "UTF-8");
        hints.put(EncodeHintType.MARGIN, 1);

        BitMatrix bitMatrix = qrCodeWriter.encode(content, BarcodeFormat.QR_CODE, size, size, hints);

        ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
        MatrixToImageWriter.writeToStream(bitMatrix, "PNG", outputStream);

        return outputStream.toByteArray();
    }
}
