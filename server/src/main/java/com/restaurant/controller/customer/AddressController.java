package com.restaurant.controller.customer;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.restaurant.common.BusinessException;
import com.restaurant.common.Result;
import com.restaurant.entity.DeliveryAddress;
import com.restaurant.mapper.DeliveryAddressMapper;
import jakarta.validation.Valid;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/customer/address")
@RequiredArgsConstructor
public class AddressController {

    private final DeliveryAddressMapper addressMapper;

    @GetMapping("/list")
    public Result<?> list(@RequestParam String openid) {
        List<DeliveryAddress> addresses = addressMapper.selectList(
                new LambdaQueryWrapper<DeliveryAddress>()
                        .eq(DeliveryAddress::getOpenid, openid)
                        .orderByDesc(DeliveryAddress::getIsDefault)
                        .orderByDesc(DeliveryAddress::getUpdatedAt));
        return Result.ok(addresses);
    }

    @GetMapping("/{id}")
    public Result<?> get(@PathVariable Long id) {
        DeliveryAddress addr = addressMapper.selectById(id);
        if (addr == null) throw new BusinessException("地址不存在");
        return Result.ok(addr);
    }

    @PostMapping
    @Transactional
    public Result<?> create(@Valid @RequestBody DeliveryAddress req) {
        if (req.getIsDefault() != null && req.getIsDefault() == 1) {
            clearDefault(req.getOpenid());
        }
        addressMapper.insert(req);
        return Result.ok(req);
    }

    @PutMapping("/{id}")
    @Transactional
    public Result<?> update(@PathVariable Long id, @Valid @RequestBody DeliveryAddress req) {
        DeliveryAddress existing = addressMapper.selectById(id);
        if (existing == null) throw new BusinessException("地址不存在");

        req.setId(id);
        if (req.getIsDefault() != null && req.getIsDefault() == 1) {
            clearDefault(existing.getOpenid());
        }
        addressMapper.updateById(req);
        return Result.ok(req);
    }

    @DeleteMapping("/{id}")
    public Result<?> delete(@PathVariable Long id) {
        addressMapper.deleteById(id);
        return Result.ok("删除成功");
    }

    private void clearDefault(String openid) {
        DeliveryAddress defaultAddr = addressMapper.selectOne(
                new LambdaQueryWrapper<DeliveryAddress>()
                        .eq(DeliveryAddress::getOpenid, openid)
                        .eq(DeliveryAddress::getIsDefault, 1));
        if (defaultAddr != null) {
            defaultAddr.setIsDefault(0);
            addressMapper.updateById(defaultAddr);
        }
    }
}
