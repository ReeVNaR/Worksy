package com.worksy;

import com.worksy.modules.attendance.entity.AttendanceLog;
import com.worksy.modules.feed.entity.Comment;
import com.worksy.modules.feed.entity.Like;
import com.worksy.modules.feed.entity.Post;
import com.worksy.modules.hr.entity.HrRequest;
import com.worksy.modules.leave.entity.LeaveBalance;
import com.worksy.modules.leave.entity.LeaveRequest;
import com.worksy.modules.messaging.entity.Channel;
import com.worksy.modules.messaging.entity.Message;
import com.worksy.modules.notifications.entity.Notification;
import com.worksy.modules.organization.entity.Department;
import com.worksy.modules.organization.entity.Employee;
import com.worksy.modules.organization.entity.Role;
import com.worksy.modules.ticketing.entity.Ticket;
import com.worksy.modules.ticketing.entity.TicketComment;
import org.hibernate.boot.Metadata;
import org.hibernate.boot.MetadataSources;
import org.hibernate.boot.registry.StandardServiceRegistry;
import org.hibernate.boot.registry.StandardServiceRegistryBuilder;
import org.hibernate.cfg.Environment;
import org.junit.jupiter.api.Test;

import java.util.Set;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

class JpaSchemaMappingTest {

    @Test
    void allCoreEntitiesMapCleanlyInHibernateForMySql() {
        StandardServiceRegistry registry = new StandardServiceRegistryBuilder()
                .applySetting(Environment.DIALECT, "org.hibernate.dialect.MySQLDialect")
                .applySetting("hibernate.temp.use_jdbc_metadata_defaults", "false")
                .build();

        try {
            Metadata metadata = new MetadataSources(registry)
                    .addAnnotatedClasses(
                            Department.class,
                            Role.class,
                            Employee.class,
                            Post.class,
                            Comment.class,
                            Like.class,
                            Channel.class,
                            Message.class,
                            Ticket.class,
                            TicketComment.class,
                            HrRequest.class,
                            Notification.class,
                            AttendanceLog.class,
                            LeaveBalance.class,
                            LeaveRequest.class
                    )
                    .buildMetadata();

            Set<String> tableNames = metadata.getEntityBindings().stream()
                    .map(binding -> binding.getTable().getName())
                    .collect(Collectors.toSet());

            assertThat(tableNames).containsExactlyInAnyOrder(
                    "departments",
                    "roles",
                    "employees",
                    "posts",
                    "comments",
                    "likes",
                    "channels",
                    "messages",
                    "tickets",
                    "ticket_comments",
                    "hr_requests",
                    "notifications",
                    "attendance_logs",
                    "leave_balances",
                    "leave_requests"
            );
        } finally {
            StandardServiceRegistryBuilder.destroy(registry);
        }
    }
}
