import { render, screen } from '@testing-library/react'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { getHealth } from './api/health'
import { getMe } from './api/me'
import { getRoadNetwork } from './api/simulation'
import { useAuth } from './auth/useAuth'
import App from './App'

vi.mock('./api/health')
vi.mock('./api/me')
vi.mock('./api/simulation')
vi.mock('./auth/auth')
vi.mock('./auth/useAuth')

describe('App', () => {
  beforeEach(() => {
    vi.mocked(getHealth).mockResolvedValue({ status: 'UP' })
    vi.mocked(getRoadNetwork).mockResolvedValue({ roads: [] })
    vi.mocked(getMe).mockResolvedValue({ uid: 'uid-1', email: 'planner@example.com', role: 'PLANNER' })
  })

  it('showsTheApplicationTitleWhileTheSessionIsLoading', () => {
    vi.mocked(useAuth).mockReturnValue({ user: null, loading: true })

    render(<App />)

    expect(
      screen.getByRole('heading', { name: 'Resilient City Planning Simulator' }),
    ).toBeInTheDocument()
    expect(screen.queryByRole('form', { name: 'Sign in' })).not.toBeInTheDocument()
  })

  it('showsOnlyTheLoginFormWhenSignedOut', () => {
    vi.mocked(useAuth).mockReturnValue({ user: null, loading: false })

    render(<App />)

    expect(screen.getByRole('form', { name: 'Sign in' })).toBeInTheDocument()
    expect(screen.queryByText(/Backend/)).not.toBeInTheDocument()
    expect(screen.queryByRole('button', { name: 'Run simulation' })).not.toBeInTheDocument()
  })

  it('showsTheAccountBarAndBackendHealthWhenSignedIn', async () => {
    vi.mocked(useAuth).mockReturnValue({
      user: { uid: 'uid-1', email: 'planner@example.com', role: 'PLANNER' },
      loading: false,
    })

    render(<App />)

    expect(screen.getByText(/Signed in as planner@example.com \(PLANNER\)/)).toBeInTheDocument()
    expect(await screen.findByText(/Backend confirms: planner@example.com · role PLANNER/)).toBeInTheDocument()
    expect(await screen.findByText('Backend: UP')).toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'Run simulation' })).toBeEnabled()
    expect(screen.queryByRole('form', { name: 'Sign in' })).not.toBeInTheDocument()
  })

  it('keepsTheSimulationButtonDisabledForAnAuditor', () => {
    vi.mocked(useAuth).mockReturnValue({
      user: { uid: 'uid-2', email: 'auditor@example.com', role: 'AUDITOR' },
      loading: false,
    })

    render(<App />)

    expect(screen.getByRole('button', { name: 'Run simulation' })).toBeDisabled()
  })
})
