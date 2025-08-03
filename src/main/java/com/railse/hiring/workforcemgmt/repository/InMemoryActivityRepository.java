package com.railse.hiring.workforcemgmt.repository;

import com.railse.hiring.workforcemgmt.model.TaskActivity;
import com.railse.hiring.workforcemgmt.model.TaskComment;
import org.springframework.stereotype.Repository;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

@Repository
public class InMemoryActivityRepository implements ActivityRepository {

    private final Map<Long, List<TaskActivity>> activityMap = new ConcurrentHashMap<>();
    private final Map<Long, List<TaskComment>> commentMap = new ConcurrentHashMap<>();

    @Override
    public List<TaskActivity> findActivityByTaskId(Long taskId) {
        return activityMap.getOrDefault(taskId, new ArrayList<>());
    }

    @Override
    public List<TaskComment> findCommentsByTaskId(Long taskId) {
        return commentMap.getOrDefault(taskId, new ArrayList<>());
    }

    @Override
    public void saveActivity(TaskActivity activity) {
        activityMap.computeIfAbsent(activity.getTaskId(), k -> new ArrayList<>()).add(activity);
    }

    @Override
    public void saveComment(TaskComment comment) {
        commentMap.computeIfAbsent(comment.getTaskId(), k -> new ArrayList<>()).add(comment);
    }
}
