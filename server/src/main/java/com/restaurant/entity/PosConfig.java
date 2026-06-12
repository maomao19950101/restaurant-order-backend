package com.restaurant.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 收银台配置实体
 */
@Data
@TableName("pos_config")
public class PosConfig {
    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 餐厅ID
     */
    private Long restaurantId;

    /**
     * 收银台名称
     */
    private String posName;

    /**
     * 打印机类型：usb=USB, network=网络, bluetooth=蓝牙
     */
    private String printerType;

    /**
     * 打印机地址
     */
    private String printerAddress;

    /**
     * 自动打印小票
     */
    private Integer autoPrint;

    /**
     * 是否有钱箱
     */
    private Integer cashDrawer;

    /**
     * 是否有扫码枪
     */
    private Integer barcodeScanner;

    /**
     * 其他配置(JSON)
     */
    private String configJson;

    /**
     * 创建时间
     */
    private LocalDateTime createdAt;

    /**
     * 更新时间
     */
    private LocalDateTime updatedAt;
}
