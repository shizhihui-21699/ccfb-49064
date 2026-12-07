package com.school.audit.result;

import com.school.audit.model.Credits;

/**
 * 一条补修建议课程。
 *
 * @param slotId 若该课用于满足某个未通过的课程槽（必修/限选），则为槽 id；
 *               纯学分凑数课程为 {@code null}
 * @param reason 推荐理由
 */
public record MakeupItem(
        String courseCode,
        String courseName,
        Credits credits,
        String reason,
        String slotId) {

    public boolean forced() {
        return slotId != null;
    }
}
