package com.restaurant.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.restaurant.common.BusinessException;
import com.restaurant.entity.Order;
import com.restaurant.entity.OrderItem;
import com.restaurant.entity.PrintTask;
import com.restaurant.entity.PrinterConfig;
import com.restaurant.mapper.OrderItemMapper;
import com.restaurant.mapper.OrderMapper;
import com.restaurant.mapper.PrintTaskMapper;
import com.restaurant.mapper.PrinterConfigMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.OutputStream;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

/**
 * 打印机服务 - 热敏打印机支持
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PrinterService {

    private final PrinterConfigMapper printerConfigMapper;
    private final PrintTaskMapper printTaskMapper;
    private final OrderMapper orderMapper;
    private final OrderItemMapper orderItemMapper;

    /**
     * ESC/POS 指令常量
     */
    private static final byte[] ESC_INIT = {0x1B, 0x40}; // 初始化
    private static final byte[] ESC_ALIGN_CENTER = {0x1B, 0x61, 0x01}; // 居中
    private static final byte[] ESC_ALIGN_LEFT = {0x1B, 0x61, 0x00}; // 左对齐
    private static final byte[] ESC_BOLD_ON = {0x1B, 0x45, 0x01}; // 加粗开
    private static final byte[] ESC_BOLD_OFF = {0x1B, 0x45, 0x00}; // 加粗关
    private static final byte[] ESC_CUT = {0x1D, 0x56, 0x00}; // 切纸
    private static final byte[] ESC_FONT_SIZE_2X = {0x1D, 0x21, 0x11}; // 2倍大小
    private static final byte[] ESC_FONT_SIZE_NORMAL = {0x1D, 0x21, 0x00}; // 正常大小

    /**
     * 获取打印机列表
     */
    public List<PrinterConfig> getPrinters(Long restaurantId) {
        return printerConfigMapper.selectList(
                new LambdaQueryWrapper<PrinterConfig>()
                        .eq(PrinterConfig::getRestaurantId, restaurantId)
                        .eq(PrinterConfig::getStatus, 1));
    }

    /**
     * 保存打印机配置
     */
    public PrinterConfig savePrinter(PrinterConfig printer) {
        if (printer.getId() != null) {
            printerConfigMapper.updateById(printer);
        } else {
            printerConfigMapper.insert(printer);
        }
        return printer;
    }

    /**
     * 删除打印机
     */
    public void deletePrinter(Long id) {
        printerConfigMapper.deleteById(id);
    }

    /**
     * 打印订单小票
     */
    @Transactional
    public PrintTask printReceipt(Long printerId, Long orderId) {
        PrinterConfig printer = printerConfigMapper.selectById(printerId);
        if (printer == null) {
            throw new BusinessException("打印机不存在");
        }

        // 生成打印内容
        String content = generateReceiptContent(orderId);

        // 创建打印任务
        PrintTask task = new PrintTask();
        task.setRestaurantId(printer.getRestaurantId());
        task.setPrinterId(printerId);
        task.setOrderId(orderId);
        task.setType("receipt");
        task.setContent(content);
        task.setStatus(0);
        printTaskMapper.insert(task);

        // 异步执行打印
        executePrint(task, printer);

        return task;
    }

    /**
     * 打印厨房单
     */
    @Transactional
    public PrintTask printKitchenOrder(Long printerId, Long orderId) {
        PrinterConfig printer = printerConfigMapper.selectById(printerId);
        if (printer == null) {
            throw new BusinessException("打印机不存在");
        }

        // 生成厨房单内容
        String content = generateKitchenContent(orderId);

        // 创建打印任务
        PrintTask task = new PrintTask();
        task.setRestaurantId(printer.getRestaurantId());
        task.setPrinterId(printerId);
        task.setOrderId(orderId);
        task.setType("kitchen");
        task.setContent(content);
        task.setStatus(0);
        printTaskMapper.insert(task);

        // 异步执行打印
        executePrint(task, printer);

        return task;
    }

    /**
     * 自动打印（订单创建时调用）
     */
    public void autoPrint(Long restaurantId, Long orderId) {
        // 查找自动打印的打印机
        List<PrinterConfig> printers = printerConfigMapper.selectList(
                new LambdaQueryWrapper<PrinterConfig>()
                        .eq(PrinterConfig::getRestaurantId, restaurantId)
                        .eq(PrinterConfig::getAutoPrint, 1)
                        .eq(PrinterConfig::getStatus, 1));

        for (PrinterConfig printer : printers) {
            try {
                if ("kitchen".equals(printer.getType())) {
                    printKitchenOrder(printer.getId(), orderId);
                } else {
                    printReceipt(printer.getId(), orderId);
                }
            } catch (Exception e) {
                log.error("自动打印失败: printer={}, error={}", printer.getName(), e.getMessage());
            }
        }
    }

    /**
     * 获取打印任务列表
     */
    public List<PrintTask> getPrintTasks(Long restaurantId, Integer status, int page, int size) {
        LambdaQueryWrapper<PrintTask> wrapper = new LambdaQueryWrapper<PrintTask>()
                .eq(PrintTask::getRestaurantId, restaurantId);

        if (status != null) {
            wrapper.eq(PrintTask::getStatus, status);
        }

        wrapper.orderByDesc(PrintTask::getCreatedAt);
        wrapper.last("LIMIT " + size + " OFFSET " + (page - 1) * size);

        return printTaskMapper.selectList(wrapper);
    }

    /**
     * 重试打印任务
     */
    public void retryPrintTask(Long taskId) {
        PrintTask task = printTaskMapper.selectById(taskId);
        if (task == null) {
            throw new BusinessException("任务不存在");
        }

        PrinterConfig printer = printerConfigMapper.selectById(task.getPrinterId());
        if (printer == null) {
            throw new BusinessException("打印机不存在");
        }

        task.setStatus(0);
        task.setErrorMsg(null);
        printTaskMapper.updateById(task);

        executePrint(task, printer);
    }

    /**
     * 生成小票内容
     */
    private String generateReceiptContent(Long orderId) {
        Order order = orderMapper.selectById(orderId);
        if (order == null) return "";

        List<OrderItem> items = orderItemMapper.selectList(
                new LambdaQueryWrapper<OrderItem>()
                        .eq(OrderItem::getOrderId, orderId));

        StringBuilder sb = new StringBuilder();
        sb.append("================================\n");
        sb.append("          订单小票\n");
        sb.append("================================\n\n");
        sb.append("订单号: ").append(order.getOrderNo()).append("\n");
        sb.append("时间: ").append(order.getCreatedAt().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"))).append("\n");
        sb.append("--------------------------------\n");

        for (OrderItem item : items) {
            sb.append(item.getDishName());
            if (item.getSpec() != null && !item.getSpec().isEmpty()) {
                sb.append("(").append(item.getSpec()).append(")");
            }
            sb.append("\n");
            sb.append("  x").append(item.getQuantity());
            sb.append("  ¥").append(item.getSubtotal()).append("\n");
        }

        sb.append("--------------------------------\n");
        sb.append("合计: ¥").append(order.getTotalAmount()).append("\n");
        sb.append("菜品数: ").append(order.getItemCount()).append("件\n");

        if (order.getRemark() != null && !order.getRemark().isEmpty()) {
            sb.append("\n备注: ").append(order.getRemark()).append("\n");
        }

        sb.append("\n================================\n");
        sb.append("      感谢惠顾，欢迎再来！\n");
        sb.append("================================\n");

        return sb.toString();
    }

    /**
     * 生成厨房单内容
     */
    private String generateKitchenContent(Long orderId) {
        Order order = orderMapper.selectById(orderId);
        if (order == null) return "";

        List<OrderItem> items = orderItemMapper.selectList(
                new LambdaQueryWrapper<OrderItem>()
                        .eq(OrderItem::getOrderId, orderId));

        StringBuilder sb = new StringBuilder();
        sb.append("========== 厨房单 ==========\n\n");
        sb.append("桌号: ").append(order.getTableId()).append("号桌\n");
        sb.append("订单号: ").append(order.getOrderNo()).append("\n");
        sb.append("时间: ").append(order.getCreatedAt().format(DateTimeFormatter.ofPattern("HH:mm"))).append("\n");
        sb.append("----------------------------\n");

        for (OrderItem item : items) {
            sb.append("【").append(item.getDishName()).append("】");
            sb.append(" x").append(item.getQuantity()).append("\n");
            if (item.getSpec() != null && !item.getSpec().isEmpty()) {
                sb.append("  规格: ").append(item.getSpec()).append("\n");
            }
            if (item.getRemark() != null && !item.getRemark().isEmpty()) {
                sb.append("  备注: ").append(item.getRemark()).append("\n");
            }
        }

        if (order.getRemark() != null && !order.getRemark().isEmpty()) {
            sb.append("\n整单备注: ").append(order.getRemark()).append("\n");
        }

        sb.append("\n============================\n");

        return sb.toString();
    }

    /**
     * 执行打印
     */
    private void executePrint(PrintTask task, PrinterConfig printer) {
        // 更新状态为打印中
        task.setStatus(1);
        printTaskMapper.updateById(task);

        try {
            if ("network".equals(printer.getType())) {
                printNetwork(printer.getAddress(), printer.getPaperWidth(), task.getContent());
            } else {
                // USB和蓝牙打印需要本地客户端支持
                log.warn("USB/蓝牙打印需要本地客户端支持: {}", printer.getType());
                throw new BusinessException("USB/蓝牙打印需要本地客户端支持");
            }

            // 打印成功
            task.setStatus(2);
            task.setPrintedAt(LocalDateTime.now());
            printTaskMapper.updateById(task);

            log.info("打印成功: task={}", task.getId());

        } catch (Exception e) {
            // 打印失败
            task.setStatus(3);
            task.setErrorMsg(e.getMessage());
            printTaskMapper.updateById(task);

            log.error("打印失败: task={}, error={}", task.getId(), e.getMessage());
        }
    }

    /**
     * 网络打印（ESC/POS协议）
     */
    private void printNetwork(String address, int paperWidth, String content) throws Exception {
        String[] parts = address.split(":");
        String host = parts[0];
        int port = parts.length > 1 ? Integer.parseInt(parts[1]) : 9100;

        try (Socket socket = new Socket(host, port)) {
            OutputStream out = socket.getOutputStream();

            // 初始化打印机
            out.write(ESC_INIT);

            // 设置居中
            out.write(ESC_ALIGN_CENTER);

            // 打印内容
            out.write(content.getBytes(StandardCharsets.UTF_8));

            // 切纸
            out.write(ESC_CUT);

            out.flush();
        }
    }
}
