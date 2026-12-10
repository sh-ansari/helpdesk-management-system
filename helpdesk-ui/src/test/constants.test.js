import { describe, expect, it } from 'vitest';
import { formatLabel, getAllowedTransitions } from '../utils/constants';

describe('constants helpers', () => {
  it('formats enum labels cleanly', () => {
    expect(formatLabel('IN_PROGRESS')).toBe('In Progress');
    expect(formatLabel('SUPPORT_AGENT')).toBe('Support Agent');
  });

  it('enforces role-based ticket status transitions consistent with backend', () => {
    expect(getAllowedTransitions('OPEN', 'EMPLOYEE')).toEqual(['CLOSED']);
    expect(getAllowedTransitions('IN_PROGRESS', 'EMPLOYEE')).toEqual([]);
    expect(getAllowedTransitions('RESOLVED', 'EMPLOYEE')).toEqual(['CLOSED', 'IN_PROGRESS']);
    expect(getAllowedTransitions('CLOSED', 'ADMIN')).toEqual([]);
    expect(getAllowedTransitions('IN_PROGRESS', 'SUPPORT_AGENT')).toEqual(['RESOLVED', 'OPEN']);
  });
});
