package com.worksy.modules.ticketing.entity;

/**
 * Resolution workflow state of a workplace issue ticket.
 */
public enum TicketStatus {
    OPEN,
    IN_PROGRESS,
    WAITING_ON_USER,
    RESOLVED,
    CLOSED
}
