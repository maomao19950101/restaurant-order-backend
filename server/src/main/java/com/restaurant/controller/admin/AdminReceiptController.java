package com.restaurant.controller.admin;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.restaurant.common.BusinessException;
import com.restaurant.common.Result;
import com.restaurant.entity.ReceiptTemplate;
import com.restaurant.mapper.ReceiptTemplateMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/admin/receipt")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'SUPER_ADMIN')")
public class AdminReceiptController {

    private final ReceiptTemplateMapper receiptTemplateMapper;

    @GetMapping("/templates")
    public Result<?> list(@RequestParam Long restaurantId) {
        List<ReceiptTemplate> templates = receiptTemplateMapper.selectList(
                new LambdaQueryWrapper<ReceiptTemplate>()
                        .eq(ReceiptTemplate::getRestaurantId, restaurantId)
                        .orderByDesc(ReceiptTemplate::getIsDefault)
                        .orderByDesc(ReceiptTemplate::getCreatedAt));
        return Result.ok(templates);
    }

    @PostMapping("/template")
    public Result<?> save(@RequestBody ReceiptTemplate req) {
        if (req.getIsDefault() != null && req.getIsDefault() == 1) {
            clearDefault(req.getRestaurantId());
        }

        if (req.getId() != null) {
            ReceiptTemplate existing = receiptTemplateMapper.selectById(req.getId());
            if (existing == null) throw new BusinessException("模板不存在");
            existing.setName(req.getName());
            existing.setContent(req.getContent());
            existing.setIsDefault(req.getIsDefault());
            receiptTemplateMapper.updateById(existing);
            return Result.ok(existing);
        } else {
            receiptTemplateMapper.insert(req);
            return Result.ok(req);
        }
    }

    @DeleteMapping("/template/{id}")
    public Result<?> delete(@PathVariable Long id) {
        receiptTemplateMapper.deleteById(id);
        return Result.ok();
    }

    private void clearDefault(Long restaurantId) {
        ReceiptTemplate defaultTpl = receiptTemplateMapper.selectOne(
                new LambdaQueryWrapper<ReceiptTemplate>()
                        .eq(ReceiptTemplate::getRestaurantId, restaurantId)
                        .eq(ReceiptTemplate::getIsDefault, 1));
        if (defaultTpl != null) {
            defaultTpl.setIsDefault(0);
            receiptTemplateMapper.updateById(defaultTpl);
        }
    }
}
