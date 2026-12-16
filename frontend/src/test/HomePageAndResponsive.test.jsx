import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { describe, expect, it } from 'vitest';
import App from '../App';

describe('Full HomePage Experience & Responsive Controls', () => {
  it('renders full homepage sections and handles mobile menu + portal modal navigation', async () => {
    const user = userEvent.setup();
    window.history.pushState({}, '', '/');

    render(<App />);

    expect(screen.getByRole('navigation', { name: 'Primary Navigation' })).toBeInTheDocument();
    expect(screen.getByRole('region', { name: /Featured Entertainment Opportunities/i })).toBeInTheDocument();
    expect(screen.getByText('Choose Your Workspace Dashboard')).toBeInTheDocument();
    expect(screen.getByRole('button', { name: /Send an Enquiry/i })).toBeInTheDocument();

    // Responsive mobile menu toggle opens navigation drawer links
    const toggleBtn = screen.getByRole('button', { name: 'Toggle Menu' });
    expect(toggleBtn).toHaveAttribute('aria-expanded', 'false');
    await user.click(toggleBtn);
    expect(toggleBtn).toHaveAttribute('aria-expanded', 'true');

    // Open portal modal from mobile drawer button and verify dialog renders
    const mobileLoginButtons = screen.getAllByRole('button', { name: /Login \/ Sign In/i });
    await user.click(mobileLoginButtons[mobileLoginButtons.length - 1]);
    expect(screen.getByRole('dialog')).toBeInTheDocument();
    expect(screen.getByText('Sign In to Your Portal')).toBeInTheDocument();

    await user.click(screen.getByRole('button', { name: /Close portal selector/i }));
    expect(screen.queryByRole('dialog')).not.toBeInTheDocument();
  });
});
