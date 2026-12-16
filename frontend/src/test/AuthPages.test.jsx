import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import EventManagementLogin from '../pages/EventManagementLogin';
import BrandPromotionsLogin from '../pages/BrandPromotionsLogin';

describe('Portal Authentication Pages', () => {
  beforeEach(() => {
    sessionStorage.clear();
    Object.defineProperty(window, 'location', {
      configurable: true,
      writable: true,
      value: { href: 'http://localhost/' },
    });
  });

  afterEach(() => {
    vi.restoreAllMocks();
  });

  it('validates empty sign-in and stores session on EventManagementLogin success', async () => {
    const user = userEvent.setup();
    const fetchMock = vi.fn().mockResolvedValue({
      ok: true,
      headers: new Headers({ 'content-type': 'application/json' }),
      json: async () => ({
        success: true,
        fullName: 'Vikram Events',
        email: 'vikram@events.test',
        role: 'EVENT_MANAGEMENT',
        redirectUrl: '/dashboards/events.html',
      }),
    });
    vi.stubGlobal('fetch', fetchMock);

    render(<EventManagementLogin />);

    expect(screen.getByText('Welcome Back')).toBeInTheDocument();
    await user.click(screen.getByRole('button', { name: /Sign In/i }));

    expect(screen.getByRole('heading', { name: 'Sign In' })).toBeInTheDocument();

    await user.click(screen.getByRole('button', { name: /Sign In to Event Management/i }));
    expect(screen.getByRole('alert')).toHaveTextContent('Please enter both email and password.');

    await user.type(screen.getByLabelText(/Event Agency Email/i), 'vikram@events.test');
    await user.type(screen.getByLabelText(/^Password$/i), 'Secret123!');
    await user.click(screen.getByRole('button', { name: /Sign In to Event Management/i }));

    await waitFor(() => {
      expect(screen.getByRole('alert')).toHaveTextContent('Sign in successful!');
    });

    const saved = JSON.parse(sessionStorage.getItem('ew_session_EVENT_MANAGEMENT'));
    expect(saved).toMatchObject({
      fullName: 'Vikram Events',
      email: 'vikram@events.test',
      role: 'EVENT_MANAGEMENT',
    });
  });

  it('transitions from welcome screen to workspace form and validates on BrandPromotionsLogin', async () => {
    const user = userEvent.setup();
    render(<BrandPromotionsLogin />);

    expect(screen.getAllByText('BRAND PROMOTIONS PORTAL').length).toBeGreaterThan(0);
    await user.click(screen.getByRole('button', { name: 'Sign In' }));

    await waitFor(
      () => {
        expect(screen.getByText('Sign in to your workspace')).toBeInTheDocument();
      },
      { timeout: 2000 }
    );

    await user.click(screen.getByRole('button', { name: /Sign In to Brand Dashboard/i }));
    expect(screen.getByRole('alert')).toHaveTextContent('Please enter both Brand Email and Password.');
  });
});
