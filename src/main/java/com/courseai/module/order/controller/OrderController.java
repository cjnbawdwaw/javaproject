package com.courseai.module.order.controller;

import com.courseai.common.response.Result;
import com.courseai.module.order.service.OrderService;
import com.courseai.module.order.vo.OrderVO;
import com.courseai.security.utils.SecurityContextUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/order")
@RequiredArgsConstructor
public class OrderController {

    private final OrderService orderService;

    @GetMapping("/my")
    public Result<List<OrderVO>> myOrders(@RequestParam(defaultValue = "1") int page,
                                          @RequestParam(defaultValue = "50") int size) {
        Long userId = SecurityContextUtils.getCurrentUserId();
        return Result.success(orderService.getUserOrders(userId, page, size));
    }

    @GetMapping("/count")
    public Result<Long> count() {
        Long userId = SecurityContextUtils.getCurrentUserId();
        return Result.success(orderService.countByUser(userId));
    }
}
