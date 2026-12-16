import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { describe, expect, it } from 'vitest';
import WorkspaceDashboards from '../components/WorkspaceDashboards';

describe('WorkspaceDashboards 3D Deck', () => {
  it('excludes Admin from the 3D deck and cycles active card via controls', async () => {
    const user = userEvent.setup();
    render(<WorkspaceDashboards />);

    expect(screen.getByText('Choose Your Workspace Dashboard')).toBeInTheDocument();
    expect(screen.queryByRole('link', { name: /Admin Dashboard/i })).not.toBeInTheDocument();

    const professionalsLink = screen.getByRole('link', { name: /Professionals/i });
    const vendorsLink = screen.getByRole('link', { name: /Vendors Management/i });
    const eventsLink = screen.getByRole('link', { name: /Event Management/i });
    const castingLink = screen.getByRole('link', { name: /Casting Productions/i });

    // Initial activeIndex is 1 (Vendors Management)
    expect(vendorsLink).toHaveStyle('opacity: 1');
    expect(vendorsLink.style.zIndex).toBe('40');
    expect(professionalsLink).toHaveStyle('opacity: 0.94');

    await user.click(screen.getByRole('button', { name: 'Next dashboard' }));
    expect(eventsLink).toHaveStyle('opacity: 1');
    expect(eventsLink.style.zIndex).toBe('40');

    await user.click(screen.getByRole('button', { name: 'Show Casting Productions dashboard' }));
    expect(castingLink).toHaveStyle('opacity: 1');
    expect(castingLink.style.zIndex).toBe('40');
  });
});
