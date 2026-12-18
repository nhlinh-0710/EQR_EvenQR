package com.eventqr.service;

import com.eventqr.exception.ForbiddenOperationException;
import com.eventqr.exception.ResourceNotFoundException;
import com.eventqr.model.Event;
import com.eventqr.repository.CheckinRepository;
import com.eventqr.repository.EventRepository;
import com.eventqr.repository.EventTicketRepository;
import com.eventqr.repository.FeedbackRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

@Service
public class AdminEventService {

    private final EventRepository eventRepository;
    private final FeedbackRepository feedbackRepository;
    private final EventTicketRepository eventTicketRepository;
    private final CheckinRepository checkinRepository;
    private final FileStorageService fileStorageService;

    @Autowired
    public AdminEventService(
            EventRepository eventRepository,
            FeedbackRepository feedbackRepository,
            EventTicketRepository eventTicketRepository,
            CheckinRepository checkinRepository,
            FileStorageService fileStorageService
    ) {
        this.eventRepository = eventRepository;
        this.feedbackRepository = feedbackRepository;
        this.eventTicketRepository = eventTicketRepository;
        this.checkinRepository = checkinRepository;
        this.fileStorageService = fileStorageService;
    }

    @Transactional
    public void deleteEventCascade(Long eventId, Long requesterOrganizerId, boolean isAdmin) {
        Optional<Event> eventOpt = eventRepository.findById(eventId);
        if (eventOpt.isEmpty() && !eventRepository.existsById(eventId)) {
            throw new ResourceNotFoundException("Không tìm thấy sự kiện có id = " + eventId);
        }

        if (eventOpt.isPresent()) {
            Event event = eventOpt.get();
            if (!isAdmin && requesterOrganizerId != null && !event.getOrganizerId().equals(requesterOrganizerId)) {
                throw new ForbiddenOperationException("Bạn không có quyền xóa sự kiện của Ban tổ chức khác");
            }
            if (event.getImageUrl() != null && !event.getImageUrl().isBlank()) {
                fileStorageService.deleteFile(event.getImageUrl());
            }
        }

        feedbackRepository.deleteByEventId(eventId);
        checkinRepository.deleteByEventId(eventId);
        eventTicketRepository.deleteByEventId(eventId);
        eventRepository.deleteById(eventId);
    }
}
