import { fireEvent, render, screen } from '@testing-library/react'
import { describe, expect, it, vi } from 'vitest'
import PlaybackControls from './PlaybackControls'

function renderControls(overrides: Partial<Parameters<typeof PlaybackControls>[0]> = {}) {
  const handlers = {
    onToggle: vi.fn(),
    onRestart: vi.fn(),
    onSeek: vi.fn(),
    onSpeedChange: vi.fn(),
  }
  render(
    <PlaybackControls playing time={12.6} totalSteps={60} speed={4} {...handlers} {...overrides} />,
  )
  return handlers
}

describe('PlaybackControls', () => {
  it('offersPauseWhilePlayingAndPlayWhilePaused', () => {
    const { unmount } = render(
      <PlaybackControls
        playing
        time={0}
        totalSteps={10}
        speed={4}
        onToggle={vi.fn()}
        onRestart={vi.fn()}
        onSeek={vi.fn()}
        onSpeedChange={vi.fn()}
      />,
    )
    expect(screen.getByRole('button', { name: 'Pause' })).toBeInTheDocument()
    unmount()

    renderControls({ playing: false })
    expect(screen.getByRole('button', { name: 'Play' })).toBeInTheDocument()
  })

  it('showsTheCurrentStepOutOfTheTotal', () => {
    renderControls()

    expect(screen.getByText('12 / 60')).toBeInTheDocument()
    expect(screen.getByLabelText('Step')).toHaveAttribute('aria-valuetext', 'Step 12 of 60')
  })

  it('callsTheRightHandlerForEachButton', () => {
    const handlers = renderControls()

    fireEvent.click(screen.getByRole('button', { name: 'Pause' }))
    fireEvent.click(screen.getByRole('button', { name: 'Restart' }))

    expect(handlers.onToggle).toHaveBeenCalledTimes(1)
    expect(handlers.onRestart).toHaveBeenCalledTimes(1)
  })

  it('sendsTheChosenStepWhenTheSliderMoves', () => {
    const handlers = renderControls()

    fireEvent.change(screen.getByLabelText('Step'), { target: { value: '30' } })

    expect(handlers.onSeek).toHaveBeenCalledWith(30)
  })

  it('sendsTheChosenSpeedAsANumber', () => {
    const handlers = renderControls()

    fireEvent.change(screen.getByLabelText('Speed'), { target: { value: '8' } })

    expect(handlers.onSpeedChange).toHaveBeenCalledWith(8)
  })
})
