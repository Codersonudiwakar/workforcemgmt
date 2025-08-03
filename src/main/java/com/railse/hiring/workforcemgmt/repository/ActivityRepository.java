package com.railse.hiring.workforcemgmt.repository;

import com.railse.hiring.workforcemgmt.model.TaskActivity;
import com.railse.hiring.workforcemgmt.model.TaskComment;

import java.util.List;

public interface ActivityRepository {
    List<TaskActivity> findActivityByTaskId(Long taskId);
    List<TaskComment> findCommentsByTaskId(Long taskId);
    void saveActivity(TaskActivity activity);
    void saveComment(TaskComment comment);
}