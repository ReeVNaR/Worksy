package com.worksy.modules.ticketing.service;

import com.worksy.common.api.PagedResponse;
import com.worksy.common.exception.BadRequestException;
import com.worksy.common.exception.ConflictException;
import com.worksy.common.exception.ResourceNotFoundException;
import com.worksy.modules.organization.entity.Department;
import com.worksy.modules.organization.entity.Employee;
import com.worksy.modules.organization.entity.EmployeeStatus;
import com.worksy.modules.organization.repository.DepartmentRepository;
import com.worksy.modules.organization.repository.EmployeeRepository;
import com.worksy.modules.ticketing.dto.AssignTicketRequest;
import com.worksy.modules.ticketing.dto.CreateTicketCommentRequest;
import com.worksy.modules.ticketing.dto.CreateTicketRequest;
import com.worksy.modules.ticketing.dto.TicketCommentResponse;
import com.worksy.modules.ticketing.dto.TicketResponse;
import com.worksy.modules.ticketing.dto.UpdateTicketPriorityRequest;
import com.worksy.modules.ticketing.dto.UpdateTicketStatusRequest;
import com.worksy.modules.ticketing.entity.Ticket;
import com.worksy.modules.ticketing.entity.TicketCategory;
import com.worksy.modules.ticketing.entity.TicketComment;
import com.worksy.modules.ticketing.entity.TicketPriority;
import com.worksy.modules.ticketing.entity.TicketStatus;
import com.worksy.modules.ticketing.event.TicketAssignedEvent;
import com.worksy.modules.ticketing.event.TicketResolvedEvent;
import com.worksy.modules.ticketing.mapper.TicketMapper;
import com.worksy.modules.ticketing.repository.TicketCommentRepository;
import com.worksy.modules.ticketing.repository.TicketRepository;
import com.worksy.modules.ticketing.repository.TicketSpecifications;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Business service for submitting, triaging, commenting on, and resolving workplace tickets.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class TicketService {

    private static final Map<TicketStatus, Set<TicketStatus>> ALLOWED_TRANSITIONS = new EnumMap<>(TicketStatus.class);

    static {
        ALLOWED_TRANSITIONS.put(TicketStatus.OPEN,
                EnumSet.of(TicketStatus.IN_PROGRESS, TicketStatus.WAITING_ON_USER, TicketStatus.RESOLVED));
        ALLOWED_TRANSITIONS.put(TicketStatus.IN_PROGRESS,
                EnumSet.of(TicketStatus.WAITING_ON_USER, TicketStatus.RESOLVED));
        ALLOWED_TRANSITIONS.put(TicketStatus.WAITING_ON_USER,
                EnumSet.of(TicketStatus.IN_PROGRESS, TicketStatus.RESOLVED));
        ALLOWED_TRANSITIONS.put(TicketStatus.RESOLVED,
                EnumSet.of(TicketStatus.CLOSED, TicketStatus.IN_PROGRESS));
        ALLOWED_TRANSITIONS.put(TicketStatus.CLOSED, EnumSet.noneOf(TicketStatus.class));
    }

    private final TicketRepository ticketRepository;
    private final TicketCommentRepository ticketCommentRepository;
    private final EmployeeRepository employeeRepository;
    private final DepartmentRepository departmentRepository;
    private final TicketMapper ticketMapper;
    private final ApplicationEventPublisher eventPublisher;

    @Transactional
    public TicketResponse createTicket(CreateTicketRequest request, String currentEmail) {
        Employee reporter = resolveEmployee(currentEmail);
        Department department = resolveDepartment(request.departmentId());

        Ticket ticket = Ticket.builder()
                .ticketNumber(generateTicketNumber())
                .title(request.title().trim())
                .description(request.description().trim())
                .category(request.category())
                .priority(request.priority() != null ? request.priority() : TicketPriority.MEDIUM)
                .status(TicketStatus.OPEN)
                .reporter(reporter)
                .department(department)
                .build();

        Ticket saved = ticketRepository.save(ticket);
        return ticketMapper.toTicketResponse(saved, 0L);
    }

    public PagedResponse<TicketResponse> getMyTickets(
            String currentEmail,
            String search,
            TicketStatus status,
            TicketPriority priority,
            TicketCategory category,
            Pageable pageable
    ) {
        Employee current = resolveEmployee(currentEmail);
        Page<Ticket> page = ticketRepository.findAll(
                TicketSpecifications.withFilters(search, status, priority, category, current.getId(), null, null, null),
                pageable
        );
        return PagedResponse.from(page.map(ticket -> toVisibleResponse(ticket, current)));
    }

    public PagedResponse<TicketResponse> getTicketQueue(
            String currentEmail,
            String search,
            TicketStatus status,
            TicketPriority priority,
            TicketCategory category,
            Long reporterId,
            Long assigneeId,
            Long departmentId,
            Boolean unassignedOnly,
            Pageable pageable
    ) {
        Employee current = resolveEmployee(currentEmail);
        assertSupportStaff(current);

        Page<Ticket> page = ticketRepository.findAll(
                TicketSpecifications.withFilters(
                        search, status, priority, category, reporterId, assigneeId, departmentId, unassignedOnly),
                pageable
        );
        return PagedResponse.from(page.map(ticket -> toVisibleResponse(ticket, current)));
    }

    public TicketResponse getTicketById(Long ticketId, String currentEmail) {
        Employee current = resolveEmployee(currentEmail);
        Ticket ticket = findTicketOrThrow(ticketId);
        assertCanAccessTicket(ticket, current);
        return toVisibleResponse(ticket, current);
    }

    @Transactional
    public TicketResponse assignTicket(Long ticketId, AssignTicketRequest request, String currentEmail) {
        Employee actor = resolveEmployee(currentEmail);
        assertSupportStaff(actor);

        Ticket ticket = findTicketOrThrow(ticketId);
        if (ticket.getStatus() == TicketStatus.CLOSED) {
            throw new ConflictException("Closed tickets cannot be reassigned");
        }

        Employee assignee = employeeRepository.findById(request.assigneeId())
                .orElseThrow(() -> new ResourceNotFoundException("Assignee not found with id: " + request.assigneeId()));

        if (assignee.getStatus() != EmployeeStatus.ACTIVE && assignee.getStatus() != EmployeeStatus.ON_LEAVE) {
            throw new BadRequestException("Cannot assign ticket to an inactive or terminated employee");
        }
        if (!isSupportStaff(assignee)) {
            throw new BadRequestException("Tickets can only be assigned to SUPPORT_AGENT or ADMIN staff");
        }

        ticket.setAssignee(assignee);
        Ticket saved = ticketRepository.save(ticket);

        eventPublisher.publishEvent(new TicketAssignedEvent(
                saved.getId(),
                saved.getTicketNumber(),
                saved.getTitle(),
                assignee.getId(),
                actor.getId(),
                fullName(actor)
        ));

        return toVisibleResponse(saved, actor);
    }

    @Transactional
    public TicketResponse updatePriority(Long ticketId, UpdateTicketPriorityRequest request, String currentEmail) {
        Employee actor = resolveEmployee(currentEmail);
        assertSupportStaff(actor);

        Ticket ticket = findTicketOrThrow(ticketId);
        if (ticket.getStatus() == TicketStatus.CLOSED) {
            throw new ConflictException("Cannot change priority of a closed ticket");
        }

        ticket.setPriority(request.priority());
        Ticket saved = ticketRepository.save(ticket);
        return toVisibleResponse(saved, actor);
    }

    @Transactional
    public TicketResponse updateStatus(Long ticketId, UpdateTicketStatusRequest request, String currentEmail) {
        Employee actor = resolveEmployee(currentEmail);
        assertSupportStaff(actor);

        Ticket ticket = findTicketOrThrow(ticketId);
        TicketStatus currentStatus = ticket.getStatus();
        TicketStatus targetStatus = request.status();

        if (currentStatus == targetStatus) {
            throw new BadRequestException("Ticket is already in status " + targetStatus);
        }

        Set<TicketStatus> allowed = ALLOWED_TRANSITIONS.getOrDefault(currentStatus, EnumSet.noneOf(TicketStatus.class));
        if (!allowed.contains(targetStatus)) {
            throw new BadRequestException(
                    "Invalid ticket status transition from " + currentStatus + " to " + targetStatus);
        }

        ticket.setStatus(targetStatus);
        if (targetStatus == TicketStatus.RESOLVED) {
            ticket.setResolvedAt(Instant.now());
        } else if (currentStatus == TicketStatus.RESOLVED && targetStatus == TicketStatus.IN_PROGRESS) {
            ticket.setResolvedAt(null);
        }

        Ticket saved = ticketRepository.save(ticket);

        if (targetStatus == TicketStatus.RESOLVED) {
            eventPublisher.publishEvent(new TicketResolvedEvent(
                    saved.getId(),
                    saved.getTicketNumber(),
                    saved.getTitle(),
                    saved.getReporter().getId(),
                    actor.getId(),
                    fullName(actor)
            ));
        }

        return toVisibleResponse(saved, actor);
    }

    @Transactional
    public TicketCommentResponse addComment(Long ticketId, CreateTicketCommentRequest request, String currentEmail) {
        Employee actor = resolveEmployee(currentEmail);
        Ticket ticket = findTicketOrThrow(ticketId);
        assertCanAccessTicket(ticket, actor);

        if (ticket.getStatus() == TicketStatus.CLOSED) {
            throw new ConflictException("Cannot add comments to a closed ticket");
        }
        if (request.internalNote() && !isSupportStaff(actor)) {
            throw new AccessDeniedException("Only SUPPORT_AGENT or ADMIN can add internal notes");
        }

        TicketComment comment = TicketComment.builder()
                .ticket(ticket)
                .author(actor)
                .content(request.content().trim())
                .internalNote(request.internalNote())
                .build();

        TicketComment saved = ticketCommentRepository.save(comment);
        return ticketMapper.toCommentResponse(saved);
    }

    public PagedResponse<TicketCommentResponse> getComments(Long ticketId, Pageable pageable, String currentEmail) {
        Employee actor = resolveEmployee(currentEmail);
        Ticket ticket = findTicketOrThrow(ticketId);
        assertCanAccessTicket(ticket, actor);

        Page<TicketComment> page = isSupportStaff(actor)
                ? ticketCommentRepository.findByTicketId(ticketId, pageable)
                : ticketCommentRepository.findByTicketIdAndInternalNoteFalse(ticketId, pageable);

        return PagedResponse.from(page.map(ticketMapper::toCommentResponse));
    }

    private TicketResponse toVisibleResponse(Ticket ticket, Employee viewer) {
        long commentCount = isSupportStaff(viewer)
                ? ticketCommentRepository.countByTicketId(ticket.getId())
                : ticketCommentRepository.countByTicketIdAndInternalNoteFalse(ticket.getId());
        return ticketMapper.toTicketResponse(ticket, commentCount);
    }

    private void assertSupportStaff(Employee employee) {
        if (!isSupportStaff(employee)) {
            throw new AccessDeniedException("Only SUPPORT_AGENT or ADMIN can perform this helpdesk operation");
        }
    }

    private void assertCanAccessTicket(Ticket ticket, Employee employee) {
        if (isSupportStaff(employee)) {
            return;
        }
        boolean isReporter = ticket.getReporter().getId().equals(employee.getId());
        boolean isAssignee = ticket.getAssignee() != null && ticket.getAssignee().getId().equals(employee.getId());
        if (!isReporter && !isAssignee) {
            throw new AccessDeniedException("You are not authorized to access this ticket");
        }
    }

    private boolean isSupportStaff(Employee employee) {
        String role = normalizedRoleName(employee);
        return "SUPPORT_AGENT".equals(role) || "ADMIN".equals(role);
    }

    private String normalizedRoleName(Employee employee) {
        String raw = employee.getRole().getName().trim().toUpperCase();
        return raw.startsWith("ROLE_") ? raw.substring(5) : raw;
    }

    private Ticket findTicketOrThrow(Long ticketId) {
        return ticketRepository.findWithDetailsById(ticketId)
                .orElseThrow(() -> new ResourceNotFoundException("Ticket not found with id: " + ticketId));
    }

    private Employee resolveEmployee(String email) {
        String normalized = email.trim().toLowerCase();
        return employeeRepository.findWithRoleByEmailIgnoreCase(normalized)
                .orElseThrow(() -> new ResourceNotFoundException("Authenticated employee not found: " + normalized));
    }

    private Department resolveDepartment(Long departmentId) {
        if (departmentId == null) {
            return null;
        }
        return departmentRepository.findById(departmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Department not found with id: " + departmentId));
    }

    private String generateTicketNumber() {
        String candidate;
        do {
            candidate = "TKT-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        } while (ticketRepository.existsByTicketNumber(candidate));
        return candidate;
    }

    private String fullName(Employee employee) {
        return employee.getFirstName() + " " + employee.getLastName();
    }
}
