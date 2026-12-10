import { fireEvent, render, screen, waitFor, within } from '@testing-library/react';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { describe, expect, it, vi } from 'vitest';
import { AuthProvider } from '../context/AuthContext';
import { ThemeModeProvider } from '../context/ThemeContext';
import TicketDetailPage from '../pages/TicketDetailPage';
import UsersPage from '../pages/UsersPage';
import { authApi } from '../api/authApi';
import { ticketApi } from '../api/ticketApi';
import { commentApi } from '../api/commentApi';
import { userApi } from '../api/userApi';
import { TOKEN_STORAGE_KEY } from '../api/client';

vi.mock('../api/authApi', () => ({
  authApi: { login: vi.fn(), register: vi.fn(), me: vi.fn() },
}));
vi.mock('../api/ticketApi', () => ({
  ticketApi: { list: vi.fn(), getById: vi.fn(), create: vi.fn(), update: vi.fn(), assign: vi.fn(), updateStatus: vi.fn() },
}));
vi.mock('../api/commentApi', () => ({
  commentApi: { list: vi.fn(), create: vi.fn() },
}));
vi.mock('../api/userApi', () => ({
  userApi: { list: vi.fn(), listActiveAgents: vi.fn(), create: vi.fn(), update: vi.fn(), updateStatus: vi.fn() },
}));

describe('TicketDetailPage and UsersPage dialogs', () => {
  it('opens ticket detail even if agent list fails and shows edit error inside dialog', async () => {
    localStorage.setItem(TOKEN_STORAGE_KEY, 'fake-token');
    authApi.me.mockResolvedValue({ id: 1, fullName: 'System Admin', email: 'admin@helpdesk.com', role: 'ADMIN' });
    ticketApi.getById.mockResolvedValue({
      id: 1,
      ticketNumber: 'HD-00001',
      title: 'Test Ticket',
      description: 'Long enough ticket description',
      status: 'OPEN',
      priority: 'MEDIUM',
      category: 'SOFTWARE',
      createdBy: { id: 3, fullName: 'Jane Employee', email: 'employee@helpdesk.com', role: 'EMPLOYEE' },
      assignedTo: null,
      createdAt: '2026-12-10T10:00:00Z',
      updatedAt: '2026-12-10T10:00:00Z',
    });
    commentApi.list.mockResolvedValue([]);
    userApi.listActiveAgents.mockRejectedValue(new Error('Network error'));
    ticketApi.update.mockRejectedValue({
      response: { data: { message: 'Validation failed' } },
    });

    render(
      <ThemeModeProvider>
        <AuthProvider>
          <MemoryRouter initialEntries={['/tickets/1']}>
            <Routes>
              <Route path="/tickets/:id" element={<TicketDetailPage />} />
            </Routes>
          </MemoryRouter>
        </AuthProvider>
      </ThemeModeProvider>
    );

    await waitFor(() => expect(screen.getByText('Test Ticket')).toBeInTheDocument());
    fireEvent.click(screen.getByRole('button', { name: /edit ticket/i }));

    const dialog = screen.getByRole('dialog');
    fireEvent.click(within(dialog).getByRole('button', { name: /save changes/i }));

    await waitFor(() => {
      expect(within(dialog).getByText('Validation failed')).toBeInTheDocument();
    });
  });

  it('opens edit user dialog and renders update errors inside the dialog', async () => {
    localStorage.setItem(TOKEN_STORAGE_KEY, 'fake-token');
    authApi.me.mockResolvedValue({ id: 1, fullName: 'System Admin', email: 'admin@helpdesk.com', role: 'ADMIN' });
    userApi.list.mockResolvedValue({
      content: [
        { id: 2, fullName: 'Alex Support', email: 'agent@helpdesk.com', role: 'SUPPORT_AGENT', department: 'IT', active: true, createdAt: '2026-12-10T10:00:00Z' },
      ],
      totalElements: 1,
    });
    userApi.update.mockRejectedValue({
      response: { data: { message: 'Cannot demote the last active admin' } },
    });

    render(
      <ThemeModeProvider>
        <AuthProvider>
          <MemoryRouter>
            <UsersPage />
          </MemoryRouter>
        </AuthProvider>
      </ThemeModeProvider>
    );

    await waitFor(() => expect(screen.getByText('Alex Support')).toBeInTheDocument());
    fireEvent.click(screen.getByRole('button', { name: /edit user/i }));

    const dialog = screen.getByRole('dialog');
    fireEvent.click(within(dialog).getByRole('button', { name: /save changes/i }));

    await waitFor(() => {
      expect(within(dialog).getByText('Cannot demote the last active admin')).toBeInTheDocument();
    });
  });
});
