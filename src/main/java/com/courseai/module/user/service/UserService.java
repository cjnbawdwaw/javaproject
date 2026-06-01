package com.courseai.module.user.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.courseai.module.user.dto.LoginDTO;
import com.courseai.module.user.dto.RegisterDTO;
import com.courseai.module.user.dto.UpdateUserDTO;
import com.courseai.module.user.entity.User;
import com.courseai.module.user.vo.LoginVO;
import com.courseai.module.user.vo.UserVO;
import org.springframework.web.multipart.MultipartFile;

import java.util.Map;

public interface UserService extends IService<User> {

    void register(RegisterDTO dto);

    LoginVO login(LoginDTO dto);

    LoginVO refreshToken(String refreshToken);

    void logout(String token);

    UserVO getProfile(Long userId);

    UserVO updateProfile(Long userId, UpdateUserDTO dto);

    String uploadAvatar(Long userId, MultipartFile file);

    void sendVerifyCode(String email);

    Map<String, Object> getStudyStats(Long userId);

    void changePassword(Long userId, String oldPassword, String newPassword);
}
