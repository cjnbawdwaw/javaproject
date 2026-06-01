package com.courseai.module.course.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.courseai.common.entity.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("t_chapter")
public class Chapter extends BaseEntity {

    private Long courseId;
    private String title;
    private String description;
    private String videoUrl;
    private Integer duration;    // 视频时长(秒)
    private Integer sort;        // 排序
    private Integer status;      // 0-隐藏 1-显示
    private String resourceUrl;  // 附件资源
    private String subtitleUrl;  // 字幕文件
}
