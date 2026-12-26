import { useCallback } from 'react'
import { RefreshCw } from 'lucide-react'
import { api, getApiErrorMessage } from '../api/client.js'
import { useApiResource } from '../hooks/useApiResource.js'
import { Button } from '../components/ui/index.jsx'
import { MatchCard } from '../components/matches/MatchCard.jsx'
import { EmptyState, ErrorState, LoadingState, PageHeader } from '../components/common/PageComponents.jsx'

const MATCH_LISTS = {
  live: {
    endpoint: '/api/matches/live',
    title: 'Live matches',
    description: 'Live scorecards refresh automatically; delivery-by-delivery updates arrive over WebSocket in the Match Centre.',
    pollMs: 15000,
  },
  upcoming: {
    endpoint: '/api/matches/upcoming',
    title: 'Upcoming matches',
    description: 'Browse scheduled fixtures and open a match for its details.',
    pollMs: 60000,
  },
  completed: {
    endpoint: '/api/matches/completed',
    title: 'Completed matches',
    description: 'Review final results and scorecards from completed fixtures.',
    pollMs: 60000,
  },
}

export function MatchListPage({ kind = 'live', heading }) {
  const config = MATCH_LISTS[kind] || MATCH_LISTS.live
  const request = useCallback(async (signal) => {
    const { data: matches } = await api.get(config.endpoint, { signal })
    const scorecardResults = await Promise.all(matches.slice(0, 10).map(async (match) => {
      try {
        const { data } = await api.get(`/api/matches/${match.id}/scorecard`, { signal })
        return { matchId: match.id, scorecard: data, error: '' }
      } catch (error) {
        if (error.code === 'ERR_CANCELED') throw error
        return {
          matchId: match.id,
          scorecard: null,
          error: getApiErrorMessage(error, 'Scorecard unavailable.'),
        }
      }
    }))
    return { matches, scorecardResults }
  }, [config.endpoint])
  const { data, loading, error, refresh } = useApiResource(`matches-${kind}`, request, { pollMs: config.pollMs })

  if (loading && !data) return <LoadingState label={`Loading ${config.title.toLowerCase()}…`} />
  if (error && !data) return <ErrorState error={getApiErrorMessage(error)} onRetry={refresh} />

  const matchData = data || { matches: [], scorecardResults: [] }
  const scorecards = new Map(matchData.scorecardResults.map((item) => [item.matchId, item]))

  return (
    <>
      <PageHeader
        eyebrow={kind === 'live' ? 'FOLLOW EVERY BALL' : 'MATCH CENTRE'}
        title={heading || config.title}
        description={config.description}
        actions={<Button variant="secondary" size="small" onClick={refresh}><RefreshCw size={14} /> Refresh</Button>}
      />
      {error && <ErrorState error={getApiErrorMessage(error)} onRetry={refresh} />}
      {matchData.matches.length === 0
        ? <EmptyState
          title={kind === 'live' ? 'No live matches right now' : kind === 'upcoming' ? 'No upcoming fixtures' : 'No completed matches yet'}
          description={kind === 'live' ? 'Check the upcoming schedule or return when play begins.' : 'Matches will appear here when they are available.'}
          action={kind === 'live' ? { to: '/matches/upcoming', label: 'View upcoming matches' } : undefined}
        />
        : <div className="match-card-grid">
          {matchData.matches.map((match) => {
            const scoreData = scorecards.get(match.id)
            return (
              <MatchCard
                key={match.id}
                match={match}
                scorecard={scoreData?.scorecard}
                scorecardError={scoreData?.error}
              />
            )
          })}
        </div>}
    </>
  )
}

export function MatchCentreLanding() {
  return <MatchListPage kind="live" heading="Match Centre" />
}
