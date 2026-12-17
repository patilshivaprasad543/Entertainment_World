import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, describe, expect, it, vi } from 'vitest';
import Navbar from '../components/Navbar';
import { ContactModal, Footer, PortalModal } from '../components/FooterAndModals';

describe('Navbar, Footer, and Modals', () => {
  afterEach(() => {
    vi.restoreAllMocks();
  });

  it('toggles Industry Categories dropdown and triggers portal actions in Navbar', async () => {
    const user = userEvent.setup();
    const onOpenPortal = vi.fn();
    render(<Navbar onOpenPortal={onOpenPortal} />);

    const dropdownBtn = screen.getByRole('button', { name: /Industry Categories/i });
    expect(dropdownBtn).toHaveAttribute('aria-expanded', 'false');

    await user.click(dropdownBtn);
    expect(dropdownBtn).toHaveAttribute('aria-expanded', 'true');
    expect(screen.getByRole('link', { name: 'Professionals & Users' })).toHaveAttribute('href', '/unified-login.html');
    expect(screen.getByRole('link', { name: 'Brand Promotions' })).toHaveAttribute('href', '/brands-login.html');

    await user.click(screen.getAllByRole('button', { name: /Login \/ Sign In/i })[0]);
    expect(onOpenPortal).toHaveBeenCalledWith('login');

    await user.click(screen.getAllByRole('button', { name: /Join Now/i })[0]);
    expect(onOpenPortal).toHaveBeenCalledWith('register');
  });

  it('renders PortalModal in login/register mode and handles close', async () => {
    const user = userEvent.setup();
    const onClose = vi.fn();
    const { rerender } = render(<PortalModal mode="login" onClose={onClose} />);

    expect(screen.getByRole('dialog')).toBeInTheDocument();
    expect(screen.getByText('Sign In to Your Portal')).toBeInTheDocument();
    expect(screen.getByRole('link', { name: /Event Management/i })).toHaveAttribute('href', '/events-login.html');

    rerender(<PortalModal mode="register" onClose={onClose} />);
    expect(screen.getByText('Join Entertainment World')).toBeInTheDocument();

    await user.click(screen.getByRole('button', { name: /Close portal selector/i }));
    expect(onClose).toHaveBeenCalledTimes(1);
  });

  it('validates and submits ContactModal enquiry form via API', async () => {
    const user = userEvent.setup();
    const onOpenContact = vi.fn();
    const fetchMock = vi.fn().mockResolvedValue({ ok: true, json: async () => ({ id: 1 }) });
    vi.stubGlobal('fetch', fetchMock);

    render(
      <>
        <Footer onOpenContact={onOpenContact} />
        <ContactModal open={true} onClose={vi.fn()} />
      </>
    );

    await user.click(screen.getByRole('button', { name: /Send an Enquiry/i }));
    expect(onOpenContact).toHaveBeenCalledTimes(1);

    await user.click(screen.getByRole('button', { name: /Send Message/i }));
    expect(screen.getByText('Please complete all fields.')).toBeInTheDocument();

    await user.type(screen.getByPlaceholderText('Your Full Name'), 'Asha Verma');
    await user.type(screen.getByPlaceholderText('Your Email Address'), 'asha@example.com');
    await user.type(screen.getByPlaceholderText('Tell us how we can help...'), 'Need pricing details');
    await user.click(screen.getByRole('button', { name: /Send Message/i }));

    await waitFor(() => {
      expect(screen.getByText('Message sent! Our team will reach out shortly.')).toBeInTheDocument();
    });
    expect(fetchMock).toHaveBeenCalledWith(
      '/api/public/contact-enquiries',
      expect.objectContaining({
        method: 'POST',
        body: JSON.stringify({
          name: 'Asha Verma',
          email: 'asha@example.com',
          message: 'Need pricing details',
        }),
      })
    );
  });
});
