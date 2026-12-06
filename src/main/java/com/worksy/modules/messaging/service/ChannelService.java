package com.worksy.modules.messaging.service;

import com.worksy.common.api.PagedResponse;
import com.worksy.common.exception.BadRequestException;
import com.worksy.common.exception.ConflictException;
import com.worksy.common.exception.ResourceNotFoundException;
import com.worksy.modules.messaging.dto.ChannelResponse;
import com.worksy.modules.messaging.dto.CreateChannelRequest;
import com.worksy.modules.messaging.entity.Channel;
import com.worksy.modules.messaging.entity.ChannelType;
import com.worksy.modules.messaging.mapper.MessagingMapper;
import com.worksy.modules.messaging.repository.ChannelRepository;
import com.worksy.modules.messaging.repository.ChannelSpecifications;
import com.worksy.modules.organization.entity.Department;
import com.worksy.modules.organization.entity.Employee;
import com.worksy.modules.organization.repository.DepartmentRepository;
import com.worksy.modules.organization.repository.EmployeeRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.Locale;
import java.util.UUID;

/**
 * Business service for managing communication channels and visibility rules.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ChannelService {

    private final ChannelRepository channelRepository;
    private final DepartmentRepository departmentRepository;
    private final EmployeeRepository employeeRepository;
    private final MessagingMapper messagingMapper;

    @Transactional
    public ChannelResponse createChannel(CreateChannelRequest request, String currentEmail) {
        Employee creator = resolveEmployee(currentEmail);
        ChannelType type = request.channelType() != null ? request.channelType() : ChannelType.PUBLIC;

        Department department = null;
        if (type == ChannelType.DEPARTMENT) {
            if (request.departmentId() == null) {
                throw new BadRequestException("Department ID is required for DEPARTMENT channels");
            }
            department = resolveDepartment(request.departmentId());
            boolean sameDepartment = creator.getDepartment() != null
                    && creator.getDepartment().getId().equals(department.getId());
            if (!sameDepartment && !isPrivilegedManager(creator)) {
                throw new AccessDeniedException("You cannot create a channel for another department");
            }
        } else if (request.departmentId() != null) {
            department = resolveDepartment(request.departmentId());
        }

        String slug = StringUtils.hasText(request.slug())
                ? request.slug().trim().toLowerCase(Locale.ROOT)
                : generateSlug(request.name());

        if (channelRepository.existsBySlugIgnoreCase(slug)) {
            throw new ConflictException("Channel slug already exists: " + slug);
        }

        Channel saved = channelRepository.save(Channel.builder()
                .name(request.name().trim())
                .slug(slug)
                .description(trimToNull(request.description()))
                .channelType(type)
                .department(department)
                .createdBy(creator)
                .archived(false)
                .build());

        return messagingMapper.toChannelResponse(saved);
    }

    public PagedResponse<ChannelResponse> getVisibleChannels(
            String currentEmail,
            String search,
            ChannelType channelType,
            Long departmentId,
            Boolean archived,
            Pageable pageable
    ) {
        Employee current = resolveEmployee(currentEmail);
        Long userDeptId = current.getDepartment() != null ? current.getDepartment().getId() : null;
        Page<Channel> page = channelRepository.findAll(
                ChannelSpecifications.visibleChannels(
                        search, channelType, departmentId, archived,
                        current.getId(), userDeptId, isAdmin(current)
                ),
                pageable
        );
        return PagedResponse.from(page.map(messagingMapper::toChannelResponse));
    }

    public ChannelResponse getChannelById(Long channelId, String currentEmail) {
        Employee current = resolveEmployee(currentEmail);
        Channel channel = findChannelWithAccess(channelId, current);
        return messagingMapper.toChannelResponse(channel);
    }

    @Transactional
    public ChannelResponse archiveChannel(Long channelId, String currentEmail) {
        Employee current = resolveEmployee(currentEmail);
        Channel channel = findChannelOrThrow(channelId);
        if (!channel.getCreatedBy().getId().equals(current.getId()) && !isAdmin(current)) {
            throw new AccessDeniedException("Only the channel creator or ADMIN can archive this channel");
        }
        channel.setArchived(true);
        Channel saved = channelRepository.save(channel);
        return messagingMapper.toChannelResponse(saved);
    }

    public Channel findChannelWithAccess(Long channelId, Employee employee) {
        Channel channel = findChannelOrThrow(channelId);
        assertCanAccessChannel(channel, employee);
        return channel;
    }

    public void assertCanAccessChannel(Channel channel, Employee employee) {
        if (isAdmin(employee) || channel.getChannelType() == ChannelType.PUBLIC) {
            return;
        }
        if (channel.getChannelType() == ChannelType.PRIVATE) {
            if (!channel.getCreatedBy().getId().equals(employee.getId())) {
                throw new AccessDeniedException("You do not have access to this private channel");
            }
            return;
        }
        if (channel.getChannelType() == ChannelType.DEPARTMENT) {
            Long channelDeptId = channel.getDepartment() != null ? channel.getDepartment().getId() : null;
            Long empDeptId = employee.getDepartment() != null ? employee.getDepartment().getId() : null;
            if (channelDeptId == null || !channelDeptId.equals(empDeptId)) {
                throw new AccessDeniedException("You do not have access to this department channel");
            }
        }
    }

    public Employee resolveEmployee(String email) {
        String normalized = email.trim().toLowerCase(Locale.ROOT);
        return employeeRepository.findWithRoleByEmailIgnoreCase(normalized)
                .orElseThrow(() -> new ResourceNotFoundException("Authenticated employee not found: " + normalized));
    }

    public boolean isAdmin(Employee employee) {
        return "ADMIN".equals(normalizedRoleName(employee));
    }

    private boolean isPrivilegedManager(Employee employee) {
        String role = normalizedRoleName(employee);
        return "ADMIN".equals(role) || "HR_MANAGER".equals(role);
    }

    private String normalizedRoleName(Employee employee) {
        String raw = employee.getRole().getName().trim().toUpperCase(Locale.ROOT);
        return raw.startsWith("ROLE_") ? raw.substring(5) : raw;
    }

    private Channel findChannelOrThrow(Long channelId) {
        return channelRepository.findWithDetailsById(channelId)
                .orElseThrow(() -> new ResourceNotFoundException("Channel not found with id: " + channelId));
    }

    private Department resolveDepartment(Long departmentId) {
        return departmentRepository.findById(departmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Department not found with id: " + departmentId));
    }

    private String generateSlug(String name) {
        String base = name.trim().toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]+", "-")
                .replaceAll("^-+|-+$", "");
        if (base.isEmpty()) {
            base = "channel-" + UUID.randomUUID().toString().substring(0, 8);
        }
        return base.length() > 100 ? base.substring(0, 100) : base;
    }

    private String trimToNull(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }
}
