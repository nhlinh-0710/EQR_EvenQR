package com.eventqr.service;

import com.eventqr.dto.EventRequest;
import com.eventqr.exception.BusinessValidationException;
import com.eventqr.exception.ForbiddenOperationException;
import com.eventqr.exception.ResourceNotFoundException;
import com.eventqr.model.Event;
import com.eventqr.repository.EventRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class EventServiceImpl implements EventService {

    private final EventRepository eventRepository;
    private final FileStorageService fileStorageService;

    @Autowired
    public EventServiceImpl(EventRepository eventRepository, FileStorageService fileStorageService) {
        this.eventRepository = eventRepository;
        this.fileStorageService = fileStorageService;
    }

    @Override
    @Transactional(readOnly = true)
    public Event getEventById(Long eventId) {
        return eventRepository.findById(eventId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy sự kiện có ID: " + eventId));
    }

    @Override
    @Transactional
    public Event createEvent(EventRequest request) throws Exception {
        Long organizerId = request.getOrganizerId();
        if (organizerId == null) {
            throw new BusinessValidationException("Thiếu thông tin organizerId. Không thể tạo sự kiện mà không biết người tạo.");
        }

        if (request.getMaxParticipants() != null && request.getMaxParticipants() < 1) {
            throw new BusinessValidationException("Số lượng người tham dự tối đa phải lớn hơn 0");
        }

        String uploadedImagePath = handleFileUpload(request.getEventImage());
        String finalImageUrl = uploadedImagePath != null ? uploadedImagePath : request.getImageUrl();

        LocalDateTime startTime = request.getEventDate();
        LocalDateTime endTime = request.getEndTime();
        if (endTime == null && startTime != null) {
            int durationHours = (request.getDuration() != null && request.getDuration() > 0) ? request.getDuration() : 2;
            endTime = startTime.plusHours(durationHours);
        }
        if (startTime != null && endTime != null && endTime.isBefore(startTime)) {
            throw new BusinessValidationException("Thời gian kết thúc không được trước thời gian bắt đầu");
        }

        Event newEvent = new Event();
        newEvent.setTitle(request.getTitle() != null ? request.getTitle().trim() : null);
        newEvent.setDescription(request.getDescription());
        newEvent.setLocation(request.getLocation() != null ? request.getLocation().trim() : null);
        newEvent.setCategory(request.getCategory());
        newEvent.setStartTime(startTime);
        newEvent.setEndTime(endTime);
        newEvent.setMaxParticipants(request.getMaxParticipants());
        newEvent.setImageUrl(finalImageUrl);
        newEvent.setStatus(resolveInitialStatus(request.getStatus(), startTime, endTime));
        newEvent.setOrganizerId(organizerId);

        LocalDateTime now = LocalDateTime.now();
        newEvent.setCreatedAt(now);
        newEvent.setUpdatedAt(now);

        return eventRepository.save(newEvent);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Event> findAll() {
        return eventRepository.findAll();
    }

    @Override
    @Transactional(readOnly = true)
    public List<Event> findByOrganizerId(Long organizerId) {
        return eventRepository.findByOrganizerIdOrderByCreatedAtDesc(organizerId);
    }

    @Override
    @Transactional(readOnly = true)
    public boolean isEventOwner(Long eventId, Long organizerId) {
        return eventRepository.existsByEventIdAndOrganizerId(eventId, organizerId);
    }

    @Override
    @Transactional
    public Event updateEvent(Long eventId, EventRequest request, Long organizerId) throws Exception {
        Event existingEvent = eventRepository.findById(eventId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy sự kiện có ID: " + eventId));

        if (!existingEvent.getOrganizerId().equals(organizerId)) {
            throw new ForbiddenOperationException("Bạn không có quyền chỉnh sửa sự kiện này");
        }

        if (request.getEventImage() != null && !request.getEventImage().isEmpty()) {
            String oldImageUrl = existingEvent.getImageUrl();
            if (oldImageUrl != null && !oldImageUrl.isEmpty()) {
                fileStorageService.deleteFile(oldImageUrl);
            }
            existingEvent.setImageUrl(handleFileUpload(request.getEventImage()));
        } else if (request.getImageUrl() != null && !request.getImageUrl().isBlank()) {
            existingEvent.setImageUrl(request.getImageUrl().trim());
        }

        if (request.getTitle() != null) {
            existingEvent.setTitle(request.getTitle().trim());
        }
        if (request.getDescription() != null) {
            existingEvent.setDescription(request.getDescription());
        }
        if (request.getLocation() != null) {
            existingEvent.setLocation(request.getLocation().trim());
        }
        if (request.getCategory() != null) {
            existingEvent.setCategory(request.getCategory());
        }
        if (request.getMaxParticipants() != null) {
            if (request.getMaxParticipants() < 1) {
                throw new BusinessValidationException("Số lượng người tham dự tối đa phải lớn hơn 0");
            }
            existingEvent.setMaxParticipants(request.getMaxParticipants());
        }
        if (request.getStatus() != null && !request.getStatus().trim().isEmpty()) {
            existingEvent.setStatus(request.getStatus().trim().toUpperCase());
        }

        if (request.getEventDate() != null) {
            existingEvent.setStartTime(request.getEventDate());
        }
        if (request.getEndTime() != null) {
            existingEvent.setEndTime(request.getEndTime());
        } else if (request.getDuration() != null && existingEvent.getStartTime() != null) {
            existingEvent.setEndTime(existingEvent.getStartTime().plusHours(request.getDuration()));
        }

        if (existingEvent.getStartTime() != null
                && existingEvent.getEndTime() != null
                && existingEvent.getEndTime().isBefore(existingEvent.getStartTime())) {
            throw new BusinessValidationException("Thời gian kết thúc không được trước thời gian bắt đầu");
        }

        existingEvent.setUpdatedAt(LocalDateTime.now());
        return eventRepository.save(existingEvent);
    }

    @Override
    @Transactional
    public void deleteEvent(Long eventId, Long organizerId) throws Exception {
        Event event = eventRepository.findById(eventId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy sự kiện có ID: " + eventId));

        if (!event.getOrganizerId().equals(organizerId)) {
            throw new ForbiddenOperationException("Bạn không có quyền xóa sự kiện này");
        }

        String imageUrl = event.getImageUrl();
        if (imageUrl != null && !imageUrl.isEmpty()) {
            fileStorageService.deleteFile(imageUrl);
        }

        eventRepository.delete(event);
    }

    private String handleFileUpload(MultipartFile file) throws Exception {
        return fileStorageService.saveFile(file);
    }

    private static String resolveInitialStatus(String requestedStatus, LocalDateTime startTime, LocalDateTime endTime) {
        if (requestedStatus != null && !requestedStatus.trim().isEmpty()) {
            return requestedStatus.trim().toUpperCase();
        }
        if (startTime == null) {
            return "DRAFT";
        }
        LocalDateTime now = LocalDateTime.now();
        if (endTime != null && endTime.isBefore(now)) {
            return "COMPLETED";
        }
        if (startTime.isAfter(now)) {
            return "UPCOMING";
        }
        return "ONGOING";
    }

    public static void updateEventStatus(Event event, LocalDateTime now) {
        String currentStatus = event.getStatus();
        if (currentStatus != null) {
            String upperStatus = currentStatus.toUpperCase();
            if ("CANCELLED".equals(upperStatus) || "DRAFT".equals(upperStatus)) {
                return;
            }
        }
        LocalDateTime startTime = event.getStartTime();
        LocalDateTime endTime = event.getEndTime();
        if (startTime == null || endTime == null) {
            event.setStatus("DRAFT");
            return;
        }
        if (now.isBefore(startTime)) {
            event.setStatus("UPCOMING");
        } else if (now.isAfter(endTime)) {
            event.setStatus("COMPLETED");
        } else {
            event.setStatus("ONGOING");
        }
    }
}
