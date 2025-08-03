package com.railse.hiring.workforcemgmt.serviceImpl;


import com.railse.hiring.workforcemgmt.dto.*;
import com.railse.hiring.workforcemgmt.exception.ResourceNotFoundException;
import com.railse.hiring.workforcemgmt.mapper.ITaskManagementMapper;
import com.railse.hiring.workforcemgmt.model.TaskActivity;
import com.railse.hiring.workforcemgmt.model.TaskComment;
import com.railse.hiring.workforcemgmt.model.TaskManagement;
import com.railse.hiring.workforcemgmt.model.enums.Priority;
import com.railse.hiring.workforcemgmt.model.enums.Task;
import com.railse.hiring.workforcemgmt.model.enums.TaskStatus;
import com.railse.hiring.workforcemgmt.repository.*;
import com.railse.hiring.workforcemgmt.response.TaskDetailResponse;
import com.railse.hiring.workforcemgmt.service.TaskManagementService;

import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

@Service
public class TaskManagementServiceImpl implements TaskManagementService {

    private final TaskRepository taskRepository;
    private final ITaskManagementMapper taskMapper;
    private final ActivityRepository activityRepository;

    public TaskManagementServiceImpl(TaskRepository taskRepository, ITaskManagementMapper taskMapper, ActivityRepository activityRepository) {
        this.taskRepository = taskRepository;
        this.taskMapper = taskMapper;
        this.activityRepository=activityRepository;
    }

    @Override
    public TaskManagementDto findTaskById(Long id) {
        TaskManagement task = taskRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Task not found with id: " + id));
        return taskMapper.modelToDto(task);
    }

    @Override
    public List<TaskManagementDto> createTasks(TaskCreateRequest createRequest) {
        List<TaskManagement> createdTasks = new ArrayList<>();
        for (TaskCreateRequest.RequestItem item : createRequest.getRequests()) {
            TaskManagement newTask = new TaskManagement();
            newTask.setReferenceId(item.getReferenceId());
            newTask.setReferenceType(item.getReferenceType());
            newTask.setTask(item.getTask());
            newTask.setAssigneeId(item.getAssigneeId());
            newTask.setPriority(item.getPriority());
            newTask.setTaskDeadlineTime(item.getTaskDeadlineTime());
            newTask.setStatus(TaskStatus.ASSIGNED);
            newTask.setDescription("New task created.");
            createdTasks.add(taskRepository.save(newTask));
            TaskManagement savedTask = taskRepository.save(newTask);

            // Log activity
            TaskActivity activity = new TaskActivity();
            activity.setTaskId(savedTask.getId());
            activity.setMessage("New task created." + item.getTask());
            activity.setTimestamp(System.currentTimeMillis());
            activityRepository.saveActivity(activity);

        }
        return taskMapper.modelListToDtoList(createdTasks);
    }

    @Override
    public List<TaskManagementDto> updateTasks(UpdateTaskRequest updateRequest) {
        List<TaskManagement> updatedTasks = new ArrayList<>();
        for (UpdateTaskRequest.RequestItem item : updateRequest.getRequests()) {
            TaskManagement task = taskRepository.findById(item.getTaskId())
                    .orElseThrow(() -> new ResourceNotFoundException("Task not found with id: " + item.getTaskId()));

            if (item.getTaskStatus() != null) {
                task.setStatus(item.getTaskStatus());

                // ✅ Log activity for status change
                TaskActivity activity = new TaskActivity();
                activity.setTaskId(item.getTaskId());
                activity.setMessage("Status changed to: " + item.getTaskStatus());
                activity.setTimestamp(System.currentTimeMillis());
                activityRepository.saveActivity(activity);
            }

            if (item.getDescription() != null) {
                task.setDescription(item.getDescription());

                //  Log activity for description change
                TaskActivity activity = new TaskActivity();
                activity.setTaskId(task.getId());
                activity.setMessage("Updated description");
                activity.setTimestamp(System.currentTimeMillis());
                activityRepository.saveActivity(activity);
            }

            updatedTasks.add(taskRepository.save(task));
        }
        return taskMapper.modelListToDtoList(updatedTasks);
    }


    @Override
    public String assignByReference(AssignByReferenceRequest request) {
        List<Task> applicableTasks = Task.getTasksByReferenceType(request.getReferenceType());
        List<TaskManagement> existingTasks = taskRepository.findByReferenceIdAndReferenceType(request.getReferenceId(), request.getReferenceType());

        // Filter out completed tasks
        List<TaskManagement> nonCompletedTasks = existingTasks.stream()
                .filter(t -> t.getStatus() != TaskStatus.COMPLETED)
                .collect(Collectors.toList());

        if (!nonCompletedTasks.isEmpty()) {
            // Assign only the first task (regardless of type)
            TaskManagement taskToAssign = nonCompletedTasks.get(0);
            taskToAssign.setAssigneeId(request.getAssigneeId());
            taskToAssign.setDescription("Reassigned task.");
            taskRepository.save(taskToAssign);

            TaskActivity activity = new TaskActivity();
            activity.setTaskId(taskToAssign.getId());
            activity.setMessage("This Task ReAssign to one user to another");
            activity.setTimestamp(System.currentTimeMillis());
            activityRepository.saveActivity(activity);

            // Cancel all the rest
            for (int i = 1; i < nonCompletedTasks.size(); i++) {
                TaskManagement taskToCancel = nonCompletedTasks.get(i);
                taskToCancel.setStatus(TaskStatus.CANCELLED);
                taskToCancel.setDescription("Cancelled - only one task allowed per reference.");
                taskRepository.save(taskToCancel);
            }
        } else {
            // Create only one new task (first applicable task type)
            if (!applicableTasks.isEmpty()) {
                TaskManagement newTask = new TaskManagement();
                newTask.setReferenceId(request.getReferenceId());
                newTask.setReferenceType(request.getReferenceType());
                newTask.setTask(applicableTasks.get(0)); // Only create the first task type
                newTask.setAssigneeId(request.getAssigneeId());
                newTask.setStatus(TaskStatus.ASSIGNED);
                newTask.setDescription("New task created.");
                newTask.setTaskDeadlineTime(System.currentTimeMillis() + 86400000); // 1 day from now
                TaskActivity activity = new TaskActivity();
                activity.setTaskId(newTask.getId());
                activity.setMessage("This Task ReAssign to one user to another");
                activity.setTimestamp(System.currentTimeMillis());
                activityRepository.saveActivity(activity);
                taskRepository.save(newTask);
            }
        }
        return "Task assigned successfully for reference " + request.getReferenceId();
    }



    @Override
    public List<TaskManagementDto> fetchTasksByDate(TaskFetchByDateRequest request) {
        List<TaskManagement> tasks = taskRepository.findByAssigneeIdIn(request.getAssigneeIds());

        long start = request.getStartDate();
        long end = request.getEndDate();

        List<TaskManagement> filteredTasks = tasks.stream()
                .filter(task -> task.getStatus() != TaskStatus.CANCELLED)
                .filter(task -> {
                    long deadline = task.getTaskDeadlineTime();
                    return (deadline >= start && deadline <= end) ||  // started within range
                            (deadline < start && task.getStatus() != TaskStatus.COMPLETED); // open & started before
                })
                .collect(Collectors.toList());

        return taskMapper.modelListToDtoList(filteredTasks);
    }
    @Override
    public TaskManagementDto updateTaskPriority(UpdateTaskPriorityRequest request) {
        TaskManagement task = taskRepository.findById(request.getTaskId())
                .orElseThrow(() -> new ResourceNotFoundException("Task not found"));

        task.setPriority(request.getPriority());
        taskRepository.save(task);
        TaskActivity activity = new TaskActivity();
        activity.setTaskId(request.getTaskId());
        activity.setMessage("Changed Task" + request.getTaskId()+"priority"+task.getPriority()+" To "+request.getPriority());
        activity.setTimestamp(System.currentTimeMillis());
        activityRepository.saveActivity(activity);

        return taskMapper.modelToDto(task);
    }

    @Override
    public List<TaskManagementDto> getTasksByPriority(Priority priority) {
        List<TaskManagement> tasks = taskRepository.findAll();
        List<TaskManagement> filtered = tasks.stream()
                .filter(t -> t.getPriority() == priority)
                .collect(Collectors.toList());

        return taskMapper.modelListToDtoList(filtered);
    }
    @Override
    public TaskDetailResponse getTaskDetails(Long taskId) {
        TaskManagement task = taskRepository.findById(taskId)
                .orElseThrow(() -> new ResourceNotFoundException("Task not found"));

        TaskDetailResponse response = new TaskDetailResponse();
        response.setTask(taskMapper.modelToDto(task));
        response.setActivityHistory(activityRepository.findActivityByTaskId(taskId));
        response.setComments(activityRepository.findCommentsByTaskId(taskId));
        return response;
    }
    @Override
    public void addComment(AddCommentRequest request) {
        TaskComment comment = new TaskComment();
        comment.setTaskId(request.getTaskId());
        comment.setUserId(request.getUserId());
        comment.setComment(request.getComment());
        comment.setTimestamp(System.currentTimeMillis());
        activityRepository.saveComment(comment);

        TaskActivity activity = new TaskActivity();
        activity.setTaskId(request.getTaskId());
        activity.setMessage("User " + request.getUserId() + " added a comment");
        activity.setTimestamp(System.currentTimeMillis());
        activityRepository.saveActivity(activity);
    }

}
