package com.courseai.module.learning.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.courseai.module.learning.entity.LearningRecord;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Mapper
public interface LearningRecordMapper extends BaseMapper<LearningRecord> {

    @Select("SELECT COALESCE(SUM(study_time), 0) FROM t_learning_record WHERE user_id = #{userId} AND deleted = 0")
    int totalStudyTime(@Param("userId") Long userId);

    @Select("SELECT COALESCE(SUM(study_time), 0) FROM t_learning_record WHERE user_id = #{userId} AND start_time >= #{since} AND deleted = 0")
    int studyTimeSince(@Param("userId") Long userId, @Param("since") LocalDateTime since);

    @Select("""
        SELECT u.id, u.nickname, u.avatar, COALESCE(SUM(lr.study_time), 0) as total_time
        FROM t_user u
        LEFT JOIN t_learning_record lr ON u.id = lr.user_id AND lr.start_time >= #{since} AND lr.deleted = 0
        WHERE u.deleted = 0
        GROUP BY u.id
        ORDER BY total_time DESC
        LIMIT #{limit}
    """)
    List<Map<String, Object>> studyRanking(@Param("since") LocalDateTime since, @Param("limit") int limit);

    @Select("SELECT DATE(start_time) as date, SUM(study_time) as total FROM t_learning_record WHERE user_id = #{userId} AND start_time >= #{since} AND deleted = 0 GROUP BY DATE(start_time) ORDER BY date")
    List<Map<String, Object>> dailyStudyStats(@Param("userId") Long userId, @Param("since") LocalDateTime since);

    @Select("""
        SELECT CAST(lr.course_id AS CHAR) as course_id, MAX(lr.create_time) as last_time,
               c.title as course_title, c.cover as course_cover,
               COALESCE(SUM(lr.study_time), 0) as total_study,
               (SELECT ch2.title FROM t_learning_progress lp2
                LEFT JOIN t_chapter ch2 ON lp2.chapter_id = ch2.id
                WHERE lp2.user_id = lr.user_id AND lp2.course_id = lr.course_id
                AND lp2.deleted = 0 ORDER BY lp2.update_time DESC LIMIT 1) as last_chapter,
               (SELECT CAST(lp3.chapter_id AS CHAR) FROM t_learning_progress lp3
                WHERE lp3.user_id = lr.user_id AND lp3.course_id = lr.course_id
                AND lp3.deleted = 0 ORDER BY lp3.update_time DESC LIMIT 1) as last_chapter_id,
               (SELECT lp4.progress FROM t_learning_progress lp4
                WHERE lp4.user_id = lr.user_id AND lp4.course_id = lr.course_id
                AND lp4.deleted = 0 ORDER BY lp4.update_time DESC LIMIT 1) as progress
        FROM t_learning_record lr
        LEFT JOIN t_course c ON lr.course_id = c.id AND c.deleted = 0
        WHERE lr.user_id = #{userId} AND lr.deleted = 0
        GROUP BY lr.course_id, c.title, c.cover
        ORDER BY last_time DESC
        LIMIT #{offset}, #{limit}
    """)
    List<Map<String, Object>> selectHistory(@Param("userId") Long userId,
                                             @Param("offset") int offset,
                                             @Param("limit") int limit);
}
