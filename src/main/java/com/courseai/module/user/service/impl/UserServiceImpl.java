package com.courseai.module.user.service.impl;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.util.RandomUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.courseai.common.constant.Constants;
import com.courseai.common.exception.BusinessException;
import com.courseai.common.response.ResultCode;
import com.courseai.common.utils.RedisUtils;
import com.courseai.module.user.dto.LoginDTO;
import com.courseai.module.user.dto.RegisterDTO;
import com.courseai.module.user.dto.UpdateUserDTO;
import com.courseai.module.user.entity.User;
import com.courseai.module.user.mapper.UserMapper;
import com.courseai.module.user.service.UserService;
import com.courseai.module.user.vo.LoginVO;
import com.courseai.module.user.vo.UserVO;
import com.courseai.security.utils.JwtUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

@Slf4j
@Service
@RequiredArgsConstructor
public class UserServiceImpl extends ServiceImpl<UserMapper, User> implements UserService {

    private final UserMapper userMapper;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtils jwtUtils;
    private final RedisUtils redisUtils;
    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private JavaMailSender mailSender;

    @Value("${courseai.upload-dir:./uploads}")
    private String uploadDir;

    @Override
    @Transactional
    public void register(RegisterDTO dto) {
        // 检查用户名
        if (userMapper.countByUsername(dto.getUsername()) > 0) {
            throw new BusinessException(ResultCode.USER_ACCOUNT_EXISTS, "用户名已存在");
        }
        // 检查邮箱
        if (dto.getEmail() != null && userMapper.countByEmail(dto.getEmail()) > 0) {
            throw new BusinessException(ResultCode.USER_ACCOUNT_EXISTS, "邮箱已被注册");
        }

        // 验证码校验
        if (dto.getVerifyCode() != null && dto.getEmail() != null) {
            String code = redisUtils.get(Constants.VERIFY_CODE + dto.getEmail());
            if (code == null || !code.equals(dto.getVerifyCode())) {
                throw new BusinessException(ResultCode.USER_CODE_ERROR);
            }
            redisUtils.delete(Constants.VERIFY_CODE + dto.getEmail());
        }

        User user = new User();
        user.setUsername(dto.getUsername());
        user.setPassword(passwordEncoder.encode(dto.getPassword()));
        user.setNickname(dto.getNickname() != null ? dto.getNickname() : "用户" + RandomUtil.randomNumbers(6));
        user.setEmail(dto.getEmail());
        user.setPhone(dto.getPhone());
        user.setRole(Constants.ROLE_USER);
        user.setStatus(0);
        user.setLoginCount(0);
        user.setTotalStudyTime(0);
        user.setContinuousCheckInDays(0);
        user.setPoints(0);

        save(user);
        log.info("用户注册成功: {}", dto.getUsername());
    }

    @Override
    public LoginVO login(LoginDTO dto) {
        User user = getOne(new LambdaQueryWrapper<User>()
                .eq(User::getUsername, dto.getUsername()));
        if (user == null) {
            throw new BusinessException(ResultCode.USER_NOT_FOUND);
        }
        if (!passwordEncoder.matches(dto.getPassword(), user.getPassword())) {
            throw new BusinessException(ResultCode.USER_PASSWORD_ERROR);
        }
        if (user.getStatus() == 1) {
            throw new BusinessException(ResultCode.USER_ACCOUNT_LOCKED);
        }

        // 生成token
        String accessToken = jwtUtils.generateToken(user.getId(), user.getUsername(), user.getRole());
        String refreshToken = jwtUtils.generateRefreshToken(user.getId(), user.getUsername(), user.getRole());

        // 更新登录信息
        user.setLoginCount(user.getLoginCount() + 1);
        user.setLastLoginTime(LocalDateTime.now());
        updateById(user);

        // 缓存session
        UserVO userVO = convertToVO(user);
        redisUtils.set(Constants.USER_SESSION + user.getId(),
                cn.hutool.json.JSONUtil.toJsonStr(userVO), 2, TimeUnit.HOURS);

        return LoginVO.builder()
                .accessToken(accessToken)
                .refreshToken(refreshToken)
                .expiresIn(7200000L)
                .userInfo(userVO)
                .build();
    }

    @Override
    public LoginVO refreshToken(String refreshToken) {
        if (!jwtUtils.validateToken(refreshToken)) {
            throw new BusinessException(ResultCode.USER_TOKEN_INVALID);
        }

        Long userId = jwtUtils.getUserIdFromToken(refreshToken);
        String username = jwtUtils.getUsernameFromToken(refreshToken);

        User user = getById(userId);
        if (user == null) {
            throw new BusinessException(ResultCode.USER_NOT_FOUND);
        }

        // 将旧refreshToken加入黑名单
        jwtUtils.blacklistToken(refreshToken);

        String newAccessToken = jwtUtils.generateToken(userId, username, user.getRole());
        String newRefreshToken = jwtUtils.generateRefreshToken(userId, username, user.getRole());

        return LoginVO.builder()
                .accessToken(newAccessToken)
                .refreshToken(newRefreshToken)
                .expiresIn(7200000L)
                .userInfo(convertToVO(user))
                .build();
    }

    @Override
    public void logout(String token) {
        jwtUtils.blacklistToken(token);
    }

    @Override
    public UserVO getProfile(Long userId) {
        // 先从缓存获取
        String cached = redisUtils.get(Constants.USER_SESSION + userId);
        if (cached != null) {
            return cn.hutool.json.JSONUtil.toBean(cached, UserVO.class);
        }

        User user = getById(userId);
        if (user == null) {
            throw new BusinessException(ResultCode.USER_NOT_FOUND);
        }
        UserVO vo = convertToVO(user);
        redisUtils.set(Constants.USER_SESSION + userId, cn.hutool.json.JSONUtil.toJsonStr(vo), 2, TimeUnit.HOURS);
        return vo;
    }

    @Override
    public UserVO updateProfile(Long userId, UpdateUserDTO dto) {
        User user = getById(userId);
        if (user == null) {
            throw new BusinessException(ResultCode.USER_NOT_FOUND);
        }

        if (dto.getNickname() != null) user.setNickname(dto.getNickname());
        if (dto.getEmail() != null) user.setEmail(dto.getEmail());
        if (dto.getPhone() != null) user.setPhone(dto.getPhone());
        if (dto.getIntro() != null) user.setIntro(dto.getIntro());
        if (dto.getGender() != null) user.setGender(dto.getGender());

        updateById(user);

        // 清除缓存
        redisUtils.delete(Constants.USER_SESSION + userId);

        return convertToVO(user);
    }

    @Override
    public String uploadAvatar(Long userId, MultipartFile file) {
        try {
            String ext = ".png";
            String originalFilename = file.getOriginalFilename();
            if (originalFilename != null && originalFilename.contains(".")) {
                ext = originalFilename.substring(originalFilename.lastIndexOf("."));
            }

            Path avatarDir = Paths.get(uploadDir, "avatars", userId.toString());
            Files.createDirectories(avatarDir);
            String filename = UUID.randomUUID() + ext;
            Path filePath = avatarDir.resolve(filename);
            file.transferTo(filePath.toFile());

            String avatarUrl = "/api/uploads/avatars/" + userId + "/" + filename;

            User user = getById(userId);
            user.setAvatar(avatarUrl);
            updateById(user);

            redisUtils.delete(Constants.USER_SESSION + userId);

            return avatarUrl;
        } catch (IOException e) {
            log.error("头像上传失败", e);
            throw new BusinessException(ResultCode.FILE_UPLOAD_ERROR);
        }
    }

    @Override
    public void sendVerifyCode(String email) {
        String code = RandomUtil.randomNumbers(6);
        redisUtils.set(Constants.VERIFY_CODE + email, code, 5, TimeUnit.MINUTES);

        if (mailSender == null) {
            log.info("验证码(未配置邮件服务): {} -> {}", email, code);
            return;
        }
        try {
            SimpleMailMessage message = new SimpleMailMessage();
            message.setTo(email);
            message.setSubject("课讯智答 - 验证码");
            message.setText("您的验证码是: " + code + "，有效期5分钟，请勿泄露。");
            mailSender.send(message);
        } catch (Exception e) {
            log.error("发送验证码邮件失败", e);
        }
    }

    @Override
    public Map<String, Object> getStudyStats(Long userId) {
        User user = getById(userId);
        Map<String, Object> stats = new HashMap<>();
        stats.put("totalStudyTime", user.getTotalStudyTime());
        stats.put("loginCount", user.getLoginCount());
        stats.put("continuousCheckInDays", user.getContinuousCheckInDays());
        stats.put("lastLoginTime", user.getLastLoginTime());
        return stats;
    }

    @Override
    public void changePassword(Long userId, String oldPassword, String newPassword) {
        User user = getById(userId);
        if (user == null) throw new BusinessException(ResultCode.USER_NOT_FOUND);
        if (!passwordEncoder.matches(oldPassword, user.getPassword())) {
            throw new BusinessException(ResultCode.USER_PASSWORD_ERROR);
        }
        user.setPassword(passwordEncoder.encode(newPassword));
        updateById(user);
    }

    private UserVO convertToVO(User user) {
        UserVO vo = new UserVO();
        BeanUtil.copyProperties(user, vo);
        return vo;
    }
}
