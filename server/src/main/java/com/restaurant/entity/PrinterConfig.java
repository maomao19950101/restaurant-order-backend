package com.restaurant.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 打印机配置实体
 */
@Data
@TableName("printer_config")
public class PrinterConfig {
    @TableId(type = IdType.AUTO)
    private Long id;

    private Long restaurantId;
    private String name;
    private String type; // network, usb, bluetooth
    private String address;
    private Integer paperWidth; // 58或80mm
    private Integer copies;
    private Integer autoPrint;
    private Integer status;
    private LocalDateTime createdAt;
}
