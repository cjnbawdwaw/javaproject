package com.courseai.module.user.controller;

import com.courseai.common.response.Result;
import com.courseai.module.user.dto.LoginDTO;
import com.courseai.module.user.dto.RegisterDTO;
import com.courseai.module.user.dto.UpdateUserDTO;
import com.courseai.module.user.service.UserService;
import com.courseai.module.user.vo.LoginVO;
import com.courseai.module.user.vo.UserVO;
import com.courseai.security.utils.SecurityContextUtils;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.Map;

@RestController
@RequestMapping("/user")
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;

    @PostMapping("/register")
    public Result<Void> register(@Valid @RequestBody RegisterDTO dto) {
        userService.register(dto);
        return Result.success("注册成功", null);
    }

    @PostMapping("/login")
    public Result<LoginVO> login(@Valid @RequestBody LoginDTO dto) {
        return Result.success(userService.login(dto));
    }

    @PostMapping("/refresh")
    public Result<LoginVO> refresh(@RequestParam String refreshToken) {
        return Result.success(userService.refreshToken(refreshToken));
    }

    @PostMapping("/logout")
    public Result<Void> logout(@RequestHeader("Authorization") String authHeader) {
        Long userId = SecurityContextUtils.getCurrentUserId();
        if (userId != null) {
            String token = authHeader.replace("Bearer ", "");
            userService.logout(token);
        }
        return Result.success();
    }

    @GetMapping("/profile")
    public Result<UserVO> profile() {
        Long userId = SecurityContextUtils.getCurrentUserId();
        return Result.success(userService.getProfile(userId));
    }

    @PutMapping("/profile")
    public Result<UserVO> updateProfile(@RequestBody UpdateUserDTO dto) {
        Long userId = SecurityContextUtils.getCurrentUserId();
        return Result.success(userService.updateProfile(userId, dto));
    }

    @PostMapping("/avatar")
    public Result<String> uploadAvatar(@RequestParam("file") MultipartFile file) {
        Long userId = SecurityContextUtils.getCurrentUserId();
        return Result.success(userService.uploadAvatar(userId, file));
    }

    @PostMapping("/verify-code")
    public Result<Void> sendVerifyCode(@RequestParam String email) {
        userService.sendVerifyCode(email);
        return Result.success();
    }

    @PutMapping("/password")
    public Result<Void> changePassword(@RequestBody Map<String, String> body) {
        Long userId = SecurityContextUtils.getCurrentUserId();
        userService.changePassword(userId, body.get("oldPassword"), body.get("newPassword"));
        return Result.success();
    }

    @GetMapping("/stats")
    public Result<Map<String, Object>> studyStats() {
        Long userId = SecurityContextUtils.getCurrentUserId();
        return Result.success(userService.getStudyStats(userId));
    }
}
