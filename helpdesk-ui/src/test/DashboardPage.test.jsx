import { fireEvent, render, screen, waitFor } from '@testing-library/react';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { describe, expect, it, vi } from 'vitest';
import { AuthProvider } from '../context/AuthContext';
import { ThemeModeProvider } from '../context/ThemeContext';
import DashboardPage from '../pages/DashboardPage';
import TicketsPage from '../pages/TicketsPage';
import { authApi } from '../api/authApi';
import { dashboardApi } from '../api/dashboardApi';
import { ticketApi } from '../api/ticketApi';
import { TOKEN_STORAGE_KEY } from '../api/client';

vi.mock('../api/authApi', () => ({
  authApi: { login: vi.fn(), register: vi.fn(), me: vi.fn() },
}));
vi.mock('../api/dashboardApi', () => ({
  dashboardApi: { getSummary: vi.fn() },
}));
vi.mock('../api/ticketApi', () => ({
  ticketApi: { list: vi.fn(), getById: vi.fn(), create: vi.fn(), update: vi.fn(), assign: vi.fn(), updateStatus: vi.fn() },
}));

describe('DashboardPage compact layout and filtering', () => {
  it('renders metrics and recent tickets, and navigates with priority filter when clicked', async () => {
    localStorage.setItem(TOKEN_STORAGE_KEY, 'fake-token');
    authApi.me.mockResolvedValue({ id: 1, fullName: 'System Admin', email: 'admin@helpdesk.com', role: 'ADMIN' });
    dashboardApi.getSummary.mockResolvedValue({
      totalTickets: 4,
      openTickets: 2,
      inProgressTickets: 1,
      resolvedTickets: 1,
      closedTickets: 0,
      unassignedTickets: 1,
      myAssignedActiveTickets: 1,
      ticketsByPriority: { LOW: 1, MEDIUM: 1, HIGH: 1, URGENT: 1 },
      ticketsByCategory: { HARDWARE: 1, SOFTWARE: 2, NETWORK: 0, ACCESS: 1, OTHER: 0 },
      recentTickets: [
        {
          id: 10,
          ticketNumber: 'HD-00010',
          title: 'VPN connection drops',
          status: 'OPEN',
          priority: 'URGENT',
          assignedTo: null,
          createdAt: '2026-12-10T10:00:00Z',
        },
      ],
    });
    ticketApi.list.mockResolvedValue({ content: [], totalElements: 0 });

    render(
      <ThemeModeProvider>
        <AuthProvider>
          <MemoryRouter initialEntries={['/dashboard']}>
            <Routes>
              <Route path="/dashboard" element={<DashboardPage />} />
              <Route path="/tickets" element={<TicketsPage />} />
            </Routes>
          </MemoryRouter>
        </AuthProvider>
      </ThemeModeProvider>
    );

    await waitFor(() => expect(screen.getByText('Tickets by Priority')).toBeInTheDocument());
    expect(screen.getByText('Tickets by Category')).toBeInTheDocument();
    expect(screen.getByText('HD-00010')).toBeInTheDocument();
    expect(screen.getByText('VPN connection drops')).toBeInTheDocument();

    fireEvent.click(screen.getAllByText('Urgent')[0]);

    await waitFor(() => {
      expect(ticketApi.list).toHaveBeenCalledWith(
        expect.objectContaining({
          priority: 'URGENT',
        })
      );
    });
  });
});
