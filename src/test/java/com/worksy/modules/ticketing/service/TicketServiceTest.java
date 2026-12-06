package com.worksy.modules.ticketing.service;

import com.worksy.common.api.PagedResponse;
import com.worksy.common.exception.BadRequestException;
import com.worksy.modules.notifications.entity.NotificationType;
import com.worksy.modules.notifications.service.NotificationService;
import com.worksy.modules.organization.entity.Department;
import com.worksy.modules.organization.entity.Employee;
import com.worksy.modules.organization.entity.EmployeeStatus;
import com.worksy.modules.organization.entity.Role;
import com.worksy.modules.organization.repository.DepartmentRepository;
import com.worksy.modules.organization.repository.EmployeeRepository;
import com.worksy.modules.ticketing.dto.AssignTicketRequest;
import com.worksy.modules.ticketing.dto.CreateTicketCommentRequest;
import com.worksy.modules.ticketing.dto.CreateTicketRequest;
import com.worksy.modules.ticketing.dto.TicketCommentResponse;
import com.worksy.modules.ticketing.dto.TicketResponse;
import com.worksy.modules.ticketing.dto.UpdateTicketStatusRequest;
import com.worksy.modules.ticketing.entity.Ticket;
import com.worksy.modules.ticketing.entity.TicketCategory;
import com.worksy.modules.ticketing.entity.TicketComment;
import com.worksy.modules.ticketing.entity.TicketPriority;
import com.worksy.modules.ticketing.entity.TicketStatus;
import com.worksy.modules.ticketing.event.TicketAssignedEvent;
import com.worksy.modules.ticketing.event.TicketNotificationListener;
import com.worksy.modules.ticketing.event.TicketResolvedEvent;
import com.worksy.modules.ticketing.mapper.TicketMapper;
import com.worksy.modules.ticketing.repository.TicketCommentRepository;
import com.worksy.modules.ticketing.repository.TicketRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TicketServiceTest {

    @Mock
    private TicketRepository ticketRepository;
    @Mock
    private TicketCommentRepository ticketCommentRepository;
    @Mock
    private EmployeeRepository employeeRepository;
    @Mock
    private DepartmentRepository departmentRepository;
    @Mock
    private ApplicationEventPublisher eventPublisher;
    @Mock
    private NotificationService notificationService;

    private TicketService ticketService;
    private TicketNotificationListener listener;

    private Employee reporter;
    private Employee unrelated;
    private Employee supportAgent;

    @BeforeEach
    void setUp() {
        ticketService = new TicketService(
                ticketRepository,
                ticketCommentRepository,
                employeeRepository,
                departmentRepository,
                new TicketMapper(),
                eventPublisher
        );
        listener = new TicketNotificationListener(notificationService);

        Department eng = Department.builder().name("Engineering").code("ENG").build();
        eng.setId(1L);

        reporter = buildEmployee(10L, "rep@worksy.com", "EMPLOYEE", eng);
        unrelated = buildEmployee(11L, "other@worksy.com", "EMPLOYEE", eng);
        supportAgent = buildEmployee(12L, "agent@worksy.com", "SUPPORT_AGENT", eng);
    }

    @Test
    void createTicket_derivesReporterAndGeneratesTicketNumber() {
        when(employeeRepository.findWithRoleByEmailIgnoreCase("rep@worksy.com")).thenReturn(Optional.of(reporter));
        when(ticketRepository.existsByTicketNumber(any())).thenReturn(false);
        when(ticketRepository.save(any(Ticket.class))).thenAnswer(inv -> {
            Ticket t = inv.getArgument(0);
            t.setId(100L);
            return t;
        });

        TicketResponse response = ticketService.createTicket(
                new CreateTicketRequest("Laptop battery issue", "Swollen battery", TicketCategory.HARDWARE, TicketPriority.HIGH, null),
                "rep@worksy.com"
        );

        assertThat(response.id()).isEqualTo(100L);
        assertThat(response.ticketNumber()).startsWith("TKT-");
        assertThat(response.status()).isEqualTo(TicketStatus.OPEN);
        assertThat(response.priority()).isEqualTo(TicketPriority.HIGH);
        assertThat(response.reporter().id()).isEqualTo(10L);
    }

    @Test
    void assignTicket_validatesStaffPermissionsAndTargetRole() {
        Ticket ticket = Ticket.builder()
                .ticketNumber("TKT-0001")
                .title("VPN access")
                .description("Cannot connect")
                .reporter(reporter)
                .status(TicketStatus.OPEN)
                .priority(TicketPriority.MEDIUM)
                .category(TicketCategory.ACCESS)
                .build();
        ticket.setId(50L);

        when(employeeRepository.findWithRoleByEmailIgnoreCase("rep@worksy.com")).thenReturn(Optional.of(reporter));
        assertThatThrownBy(() -> ticketService.assignTicket(50L, new AssignTicketRequest(12L), "rep@worksy.com"))
                .isInstanceOf(AccessDeniedException.class);

        when(employeeRepository.findWithRoleByEmailIgnoreCase("agent@worksy.com")).thenReturn(Optional.of(supportAgent));
        when(ticketRepository.findWithDetailsById(50L)).thenReturn(Optional.of(ticket));
        when(employeeRepository.findById(11L)).thenReturn(Optional.of(unrelated));

        assertThatThrownBy(() -> ticketService.assignTicket(50L, new AssignTicketRequest(11L), "agent@worksy.com"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("SUPPORT_AGENT");
    }

    @Test
    void updateStatus_enforcesLifecycleAndPublishesResolvedEvent() {
        Ticket ticket = Ticket.builder()
                .ticketNumber("TKT-0002")
                .title("Printer jam")
                .description("Floor 3 printer")
                .reporter(reporter)
                .status(TicketStatus.OPEN)
                .priority(TicketPriority.LOW)
                .category(TicketCategory.FACILITIES)
                .build();
        ticket.setId(60L);

        when(employeeRepository.findWithRoleByEmailIgnoreCase("agent@worksy.com")).thenReturn(Optional.of(supportAgent));
        when(ticketRepository.findWithDetailsById(60L)).thenReturn(Optional.of(ticket));
        when(ticketRepository.save(ticket)).thenReturn(ticket);

        assertThatThrownBy(() -> ticketService.updateStatus(
                60L, new UpdateTicketStatusRequest(TicketStatus.CLOSED), "agent@worksy.com"))
                .isInstanceOf(BadRequestException.class);

        ticketService.updateStatus(60L, new UpdateTicketStatusRequest(TicketStatus.IN_PROGRESS), "agent@worksy.com");
        TicketResponse resolved = ticketService.updateStatus(
                60L, new UpdateTicketStatusRequest(TicketStatus.RESOLVED), "agent@worksy.com");

        assertThat(resolved.status()).isEqualTo(TicketStatus.RESOLVED);
        assertThat(resolved.resolvedAt()).isNotNull();
        verify(eventPublisher).publishEvent(any(TicketResolvedEvent.class));
    }

    @Test
    void ticketVisibilityAndInternalNotesAreEnforced() {
        Ticket ticket = Ticket.builder()
                .ticketNumber("TKT-0003")
                .title("SSO issue")
                .description("Login loop")
                .reporter(reporter)
                .status(TicketStatus.OPEN)
                .priority(TicketPriority.URGENT)
                .category(TicketCategory.ACCESS)
                .build();
        ticket.setId(70L);

        when(employeeRepository.findWithRoleByEmailIgnoreCase("other@worksy.com")).thenReturn(Optional.of(unrelated));
        when(ticketRepository.findWithDetailsById(70L)).thenReturn(Optional.of(ticket));

        assertThatThrownBy(() -> ticketService.getTicketById(70L, "other@worksy.com"))
                .isInstanceOf(AccessDeniedException.class);

        when(employeeRepository.findWithRoleByEmailIgnoreCase("rep@worksy.com")).thenReturn(Optional.of(reporter));
        assertThatThrownBy(() -> ticketService.addComment(
                70L, new CreateTicketCommentRequest("Internal?", true), "rep@worksy.com"))
                .isInstanceOf(AccessDeniedException.class);

        TicketComment publicComment = TicketComment.builder()
                .ticket(ticket).author(supportAgent).content("Working on it").internalNote(false).build();
        publicComment.setId(1L);
        when(ticketCommentRepository.findByTicketIdAndInternalNoteFalse(70L, Pageable.unpaged()))
                .thenReturn(new PageImpl<>(List.of(publicComment)));

        PagedResponse<TicketCommentResponse> visible = ticketService.getComments(70L, Pageable.unpaged(), "rep@worksy.com");
        assertThat(visible.getContent()).hasSize(1);
    }

    @Test
    void notificationListenerDispatchesAssignedAndResolvedNotifications() {
        listener.onTicketAssigned(new TicketAssignedEvent(50L, "TKT-0001", "VPN access", 12L, 12L, "Agent"));
        verify(notificationService).createNotification(
                eq(12L), eq(12L), eq(NotificationType.TICKET_ASSIGNED), any(), any(), eq("TICKET"), eq(50L));

        listener.onTicketResolved(new TicketResolvedEvent(50L, "TKT-0001", "VPN access", 10L, 12L, "Agent"));
        verify(notificationService).createNotification(
                eq(10L), eq(12L), eq(NotificationType.TICKET_RESOLVED), any(), any(), eq("TICKET"), eq(50L));
    }

    private Employee buildEmployee(Long id, String email, String roleName, Department dept) {
        Role role = Role.builder().name(roleName).build();
        role.setId(id);
        Employee emp = Employee.builder()
                .employeeCode("EMP-" + id)
                .firstName("User" + id)
                .lastName("Test")
                .email(email)
                .status(EmployeeStatus.ACTIVE)
                .hireDate(LocalDate.of(2025, 1, 1))
                .department(dept)
                .role(role)
                .build();
        emp.setId(id);
        return emp;
    }
}
