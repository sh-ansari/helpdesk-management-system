import { fireEvent, render, screen, waitFor } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import { describe, expect, it, vi } from 'vitest';
import { authApi } from '../api/authApi';
import { AuthProvider } from '../context/AuthContext';
import { ThemeModeProvider } from '../context/ThemeContext';
import LoginPage from '../pages/LoginPage';

vi.mock('../api/authApi', () => ({
  authApi: {
    login: vi.fn(),
    register: vi.fn(),
    me: vi.fn(),
  },
}));

describe('LoginPage', () => {
  it('quick-fills demo credentials and submits login form', async () => {
    authApi.login.mockResolvedValue({
      accessToken: 'jwt-token',
      user: { id: 1, fullName: 'System Admin', email: 'admin@helpdesk.com', role: 'ADMIN' },
    });

    render(
      <ThemeModeProvider>
        <AuthProvider>
          <MemoryRouter>
            <LoginPage />
          </MemoryRouter>
        </AuthProvider>
      </ThemeModeProvider>
    );

    fireEvent.click(screen.getByText('Admin'));
    expect(screen.getByLabelText(/email/i)).toHaveValue('admin@helpdesk.com');

    fireEvent.click(screen.getByRole('button', { name: /sign in/i }));

    await waitFor(() => {
      expect(authApi.login).toHaveBeenCalledWith({
        email: 'admin@helpdesk.com',
        password: 'Admin@123',
      });
    });
  });

  it('toggles between light and dark color mode and persists preference', () => {
    localStorage.clear();

    render(
      <ThemeModeProvider>
        <AuthProvider>
          <MemoryRouter>
            <LoginPage />
          </MemoryRouter>
        </AuthProvider>
      </ThemeModeProvider>
    );

    const toggleButton = screen.getByRole('button', { name: /toggle color mode/i });
    fireEvent.click(toggleButton);
    expect(localStorage.getItem('helpdesk_theme_mode')).toBe('dark');

    fireEvent.click(toggleButton);
    expect(localStorage.getItem('helpdesk_theme_mode')).toBe('light');
  });
});
