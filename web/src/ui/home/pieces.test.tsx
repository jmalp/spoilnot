// @vitest-environment jsdom
import { cleanup, fireEvent, render, screen } from '@testing-library/react';
import { afterEach, expect, it, vi } from 'vitest';
import type { HomeNavigation } from './HomeScreen';
import { StartHereCard } from './pieces';

afterEach(cleanup);

it('names the Shop tab as the navigation bar does', () => {
  const openGroceries = vi.fn();
  render(<StartHereCard navigation={{ openGroceries } as unknown as HomeNavigation} />);

  fireEvent.click(screen.getByRole('button', { name: 'Shop' }));
  expect(openGroceries).toHaveBeenCalledOnce();
});
