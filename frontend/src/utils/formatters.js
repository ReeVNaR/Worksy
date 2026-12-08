export function hasAnyRole(user, roles) {
  const roleName = user?.role?.name;
  return Boolean(roleName && roles.includes(roleName));
}

export function formatDateTime(value) {
  if (!value) return '—';
  const date = new Date(value);
  return Number.isNaN(date.getTime()) ? String(value) : date.toLocaleString();
}

export function formatMinutes(totalMinutes) {
  if (totalMinutes === null || totalMinutes === undefined) return '—';
  const h = Math.floor(totalMinutes / 60);
  const m = totalMinutes % 60;
  return h > 0 ? `${h}h ${m}m` : `${m}m`;
}

export function statusBadgeClass(status) {
  switch (status) {
    case 'ACTIVE':
    case 'APPROVED':
    case 'RESOLVED':
    case 'PRESENT':
    case 'UP':
      return 'badge-success';
    case 'PENDING':
    case 'IN_REVIEW':
    case 'IN_PROGRESS':
    case 'WAITING_ON_USER':
    case 'ON_LEAVE':
    case 'LATE':
    case 'HALF_DAY':
      return 'badge-warning';
    case 'REJECTED':
    case 'TERMINATED':
    case 'URGENT':
    case 'HIGH':
    case 'DOWN':
      return 'badge-danger';
    default:
      return '';
  }
}
