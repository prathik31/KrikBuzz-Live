import { useCallback } from 'react'
import { Activity, CalendarDays, Shield, Users } from 'lucide-react'
import { Link } from 'react-router-dom'
import { api, getApiErrorMessage } from '../api/client.js'
import { useApiResource } from '../hooks/useApiResource.js'
import { Card, Button } from '../components/ui/index.jsx'
import { MatchCard } from '../components/matches/MatchCard.jsx'
import { EmptyState, ErrorState, LoadingState, PageHeader, StatCard } from '../components/common/PageComponents.jsx'
import { useAuth } from '../auth/AuthContext.jsx'

export function DashboardPage() {
  const { user } = useAuth()
  const isAdmin = user?.role === 'ADMIN'
  const request = useCallback(async (signal) => {
    const [liveResponse, upcomingResponse, completedResponse] = await Promise.all([
      api.get('/api/matches/live', { signal }),
      api.get('/api/matches/upcoming', { signal }),
      api.get('/api/matches/completed', { signal }),
    ])
    const liveMatches = liveResponse.data
    let featuredScorecard = null
    let featuredScoreError = ''
    if (liveMatches[0]) {
      try {
        const { data } = await api.get(`/api/matches/${liveMatches[0].id}/scorecard`, { signal })
        featuredScorecard = data
      } catch (error) {
        if (error.code === 'ERR_CANCELED') throw error
        featuredScoreError = getApiErrorMessage(error, 'Live score is temporarily unavailable.')
      }
    }
    return {
      liveMatches,
      upcomingMatches: upcomingResponse.data,
      completedMatches: completedResponse.data,
      featuredScorecard,
      featuredScoreError,
    }
  }, [])
  const { data, loading, error, refresh } = useApiResource('dashboard', request, { pollMs: 20000 })

  if (loading && !data) return <LoadingState label="Loading your match centre…" />
  if (error && !data) return <ErrorState error={getApiErrorMessage(error)} onRetry={refresh} />

  const dashboard = data || {
    liveMatches: [],
    upcomingMatches: [],
    completedMatches: [],
  }
  const featuredMatch = dashboard.liveMatches[0]

  return (
    <>
      <PageHeader
        eyebrow={isAdmin ? 'ADMIN OVERVIEW' : 'YOUR CRICKET HOME'}
        title={isAdmin ? 'Match operations' : `Welcome${user?.name ? `, ${user.name.split(' ')[0]}` : ' back'}`}
        description={isAdmin ? 'A live view of matches and the tools that keep the scoreboard moving.' : 'Follow the action across live, upcoming and completed matches.'}
        actions={<Button variant="secondary" size="small" onClick={refresh}>Refresh</Button>}
      />

      <section className="stats-grid" aria-label="Match counts">
        <StatCard label="Live matches" value={dashboard.liveMatches.length} detail="Updating automatically" icon={Activity} />
        <StatCard label="Upcoming" value={dashboard.upcomingMatches.length} detail="Scheduled matches" icon={CalendarDays} />
        <StatCard label="Completed" value={dashboard.completedMatches.length} detail="Final results" icon={Shield} />
        {isAdmin && (
          <StatCard
            label="Admin workspace"
            value="Ready"
            detail="Manage fixtures and rosters"
            icon={Users}
          />
        )}
      </section>

      {isAdmin && (
        <section className="quick-actions" aria-label="Admin tools">
          <Link to="/admin/matches"><span><CalendarDays size={17} /></span><strong>Manage matches</strong><small>Schedule, start and update fixtures</small></Link>
          <Link to="/admin/teams"><span><Shield size={17} /></span><strong>Manage teams</strong><small>Maintain team details</small></Link>
          <Link to="/admin/players"><span><Users size={17} /></span><strong>Manage players</strong><small>Update squad information</small></Link>
          <Link to="/admin/simulator"><span><Activity size={17} /></span><strong>Simulator control</strong><small>Run an authorized live simulation</small></Link>
        </section>
      )}

      <section className="workspace-section">
        <div className="section-title-row">
          <div><p className="eyebrow">ON THE FIELD</p><h2>Live matches</h2></div>
          <Link className="text-action" to="/matches/live">All live matches <span aria-hidden="true">→</span></Link>
        </div>
        {featuredMatch
          ? <div className="match-card-grid">
            <MatchCard
              match={featuredMatch}
              scorecard={dashboard.featuredScorecard}
              scorecardError={dashboard.featuredScoreError}
            />
          </div>
          : <EmptyState title="No live matches right now" description="Upcoming fixtures will appear here as soon as they are scheduled." action={{ to: '/matches/upcoming', label: 'View upcoming matches' }} />}
      </section>

      {error && <ErrorState error={getApiErrorMessage(error)} onRetry={refresh} />}
      <section className="dashboard-bottom-grid">
        <Card className="dashboard-spotlight">
          <div className="section-title-row">
            <div><p className="eyebrow">COMING UP</p><h2>Upcoming matches</h2></div>
            <Link className="text-action" to="/matches/upcoming">View fixtures <span aria-hidden="true">→</span></Link>
          </div>
          {dashboard.upcomingMatches.length === 0
            ? <p className="muted">No upcoming fixtures have been scheduled.</p>
            : dashboard.upcomingMatches.slice(0, 3).map((match) => (
              <Link className="compact-match-row" key={match.id} to={`/matches/${match.id}`}>
                <span><strong>{match.teamA?.shortName || 'Team A'}</strong> <span className="match-vs">vs</span> <strong>{match.teamB?.shortName || 'Team B'}</strong></span>
                <small>{match.scheduledAt ? new Date(match.scheduledAt).toLocaleString() : 'Schedule to be announced'}</small>
              </Link>
            ))}
        </Card>
        <Card className="dashboard-spotlight">
          <div className="section-title-row">
            <div><p className="eyebrow">RECENT RESULTS</p><h2>Completed matches</h2></div>
            <Link className="text-action" to="/matches/completed">All results <span aria-hidden="true">→</span></Link>
          </div>
          {dashboard.completedMatches.length === 0
            ? <p className="muted">Completed results will appear here.</p>
            : dashboard.completedMatches.slice(0, 3).map((match) => (
              <Link className="compact-match-row" key={match.id} to={`/matches/${match.id}`}>
                <span><strong>{match.teamA?.shortName || 'Team A'}</strong> <span className="match-vs">vs</span> <strong>{match.teamB?.shortName || 'Team B'}</strong></span>
                <small>{match.resultSummary || (match.winnerTeam?.teamName ? `${match.winnerTeam.teamName} won` : 'View scorecard')}</small>
              </Link>
            ))}
        </Card>
      </section>
    </>
  )
}
