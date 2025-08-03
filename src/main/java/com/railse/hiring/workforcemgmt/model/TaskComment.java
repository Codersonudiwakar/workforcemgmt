package com.railse.hiring.workforcemgmt.model;

import lombok.Data;

@Data
public class TaskComment {
    private Long taskId;
    private Long userId;
    private String comment;
    private Long timestamp;
}

