export const ROLES = ['ADMIN', 'SUPPORT_AGENT', 'EMPLOYEE'];

export const TICKET_STATUSES = ['OPEN', 'IN_PROGRESS', 'RESOLVED', 'CLOSED'];

export const TICKET_PRIORITIES = ['LOW', 'MEDIUM', 'HIGH', 'URGENT'];

export const TICKET_CATEGORIES = ['HARDWARE', 'SOFTWARE', 'NETWORK', 'ACCESS', 'OTHER'];

export const STATUS_CHIP_COLORS = {
  OPEN: 'info',
  IN_PROGRESS: 'warning',
  RESOLVED: 'success',
  CLOSED: 'default',
};

export const PRIORITY_CHIP_COLORS = {
  LOW: 'default',
  MEDIUM: 'info',
  HIGH: 'warning',
  URGENT: 'error',
};

export const ROLE_LABELS = {
  ADMIN: 'Admin',
  SUPPORT_AGENT: 'Support Agent',
  EMPLOYEE: 'Employee',
};

export function formatLabel(value) {
  if (!value) return '';
  return value
    .toLowerCase()
    .split('_')
    .map((part) => part.charAt(0).toUpperCase() + part.slice(1))
    .join(' ');
}

export function formatDateTime(isoString) {
  if (!isoString) return '—';
  return new Date(isoString).toLocaleString();
}

export function getAllowedTransitions(currentStatus, role) {
  if (!currentStatus || !role) return [];

  if (role === 'EMPLOYEE') {
    if (currentStatus === 'OPEN') return ['CLOSED'];
    if (currentStatus === 'RESOLVED') return ['CLOSED', 'IN_PROGRESS'];
    return [];
  }

  switch (currentStatus) {
    case 'OPEN':
      return ['IN_PROGRESS', 'CLOSED'];
    case 'IN_PROGRESS':
      return ['RESOLVED', 'OPEN'];
    case 'RESOLVED':
      return ['CLOSED', 'IN_PROGRESS'];
    default:
      return [];
  }
}
