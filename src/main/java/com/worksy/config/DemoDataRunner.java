package com.worksy.config;

import com.worksy.modules.feed.entity.Post;
import com.worksy.modules.feed.entity.PostType;
import com.worksy.modules.feed.repository.PostRepository;
import com.worksy.modules.leave.entity.LeaveBalance;
import com.worksy.modules.leave.entity.LeaveType;
import com.worksy.modules.leave.repository.LeaveBalanceRepository;
import com.worksy.modules.messaging.entity.Channel;
import com.worksy.modules.messaging.entity.ChannelType;
import com.worksy.modules.messaging.entity.Message;
import com.worksy.modules.messaging.entity.MessageType;
import com.worksy.modules.messaging.repository.ChannelRepository;
import com.worksy.modules.messaging.repository.MessageRepository;
import com.worksy.modules.organization.entity.Department;
import com.worksy.modules.organization.entity.Employee;
import com.worksy.modules.organization.entity.EmployeeStatus;
import com.worksy.modules.organization.entity.Role;
import com.worksy.modules.organization.repository.DepartmentRepository;
import com.worksy.modules.organization.repository.EmployeeRepository;
import com.worksy.modules.organization.repository.RoleRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;

/**
 * Seeds non-production sample departments, employees, balances, feed posts, and channels
 * only when the {@code demo} Spring profile is explicitly active.
 */
@Slf4j
@Component
@Profile("demo")
@Order(2)
@RequiredArgsConstructor
public class DemoDataRunner implements ApplicationRunner {

    private final DepartmentRepository departmentRepository;
    private final RoleRepository roleRepository;
    private final EmployeeRepository employeeRepository;
    private final LeaveBalanceRepository leaveBalanceRepository;
    private final PostRepository postRepository;
    private final ChannelRepository channelRepository;
    private final MessageRepository messageRepository;
    private final PasswordEncoder passwordEncoder;

    @Value("${app.demo.password:WorksyDemo@123}")
    private String demoPassword;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (employeeRepository.count() > 0) {
            return;
        }

        Department eng = ensureDept("ENG", "Engineering", "Product and platform engineering");
        Department hr = ensureDept("HR", "People Operations", "Human resources and employee experience");
        Department it = ensureDept("IT", "IT & Workplace", "Support desk and workplace operations");

        Role adminRole = ensureRole("ADMIN");
        Role hrRole = ensureRole("HR_MANAGER");
        Role agentRole = ensureRole("SUPPORT_AGENT");
        Role empRole = ensureRole("EMPLOYEE");

        Employee hrLead = saveEmployee("WRK-001", "Meera", "Kapoor", "hr@worksy.local",
                "Head of People Operations", hr, hrRole, null);
        Employee admin = saveEmployee("WRK-002", "Arjun", "Rao", "admin@worksy.local",
                "Platform Administrator", eng, adminRole, null);
        saveEmployee("WRK-003", "Dev", "Nair", "agent@worksy.local",
                "IT Support Specialist", it, agentRole, admin);
        Employee engineer = saveEmployee("WRK-004", "Ananya", "Sharma", "alex@worksy.local",
                "Senior Software Engineer", eng, empRole, hrLead);

        int year = LocalDate.now().getYear();
        for (Employee emp : new Employee[]{hrLead, admin, engineer}) {
            leaveBalanceRepository.save(LeaveBalance.builder()
                    .employee(emp).leaveType(LeaveType.ANNUAL).year(year).allocatedDays(18).build());
            leaveBalanceRepository.save(LeaveBalance.builder()
                    .employee(emp).leaveType(LeaveType.SICK).year(year).allocatedDays(10).build());
        }

        postRepository.save(Post.builder()
                .author(hrLead)
                .title("Welcome to Worksy Hub")
                .content("Use Worksy to check announcements, clock in, request leave, file IT tickets, and message teammates.")
                .postType(PostType.ANNOUNCEMENT)
                .pinned(true)
                .build());

        postRepository.save(Post.builder()
                .author(engineer)
                .department(eng)
                .title("Backend APIs Live!")
                .content("All 9 Worksy backend modules are up and running on Spring Boot 4.2 + Java 25.")
                .postType(PostType.UPDATE)
                .build());

        Channel general = channelRepository.save(Channel.builder()
                .name("General")
                .slug("general")
                .description("Company-wide updates and watercooler")
                .channelType(ChannelType.PUBLIC)
                .createdBy(admin)
                .build());

        messageRepository.save(Message.builder()
                .sender(admin)
                .channel(general)
                .messageType(MessageType.CHANNEL)
                .content("Welcome to #general! Feel free to say hello.")
                .build());

        log.info("Seeded Worksy demo dataset (hr@worksy.local, admin@worksy.local, agent@worksy.local, alex@worksy.local)");
    }

    private Department ensureDept(String code, String name, String desc) {
        return departmentRepository.findByCodeIgnoreCase(code)
                .orElseGet(() -> departmentRepository.save(Department.builder()
                        .code(code).name(name).description(desc).build()));
    }

    private Role ensureRole(String name) {
        return roleRepository.findByNameIgnoreCase(name)
                .orElseGet(() -> roleRepository.save(Role.builder().name(name).build()));
    }

    private Employee saveEmployee(
            String code, String first, String last, String email, String title,
            Department dept, Role role, Employee manager
    ) {
        return employeeRepository.save(Employee.builder()
                .employeeCode(code)
                .firstName(first)
                .lastName(last)
                .email(email)
                .passwordHash(passwordEncoder.encode(demoPassword))
                .jobTitle(title)
                .status(EmployeeStatus.ACTIVE)
                .hireDate(LocalDate.of(2025, 1, 15))
                .department(dept)
                .role(role)
                .manager(manager)
                .build());
    }
}
