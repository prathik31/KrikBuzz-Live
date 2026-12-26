import { ArrowUpRight, CalendarClock, MapPin } from 'lucide-react'
import { Link } from 'react-router-dom'
import { Badge, Card } from '../ui/index.jsx'

function formatScheduledTime(value) {
  if (!value) return 'Schedule to be announced'
  const date = new Date(value)
  if (Number.isNaN(date.getTime())) return String(value)
  return new Intl.DateTimeFormat(undefined, {
    dateStyle: 'medium',
    timeStyle: 'short',
  }).format(date)
}

function formatInnings(innings) {
  const data = innings?.score?.innings
  if (!data) return null
  return `${data.totalRuns ?? 0}/${data.totalWickets ?? 0} (${innings.score.overs || '0.0'})`
}

function inningsSummary(scorecard) {
  if (!scorecard?.innings?.length) return []
  return scorecard.innings.map((innings) => ({
    team: innings.score?.innings?.battingTeamName || 'Team',
    score: formatInnings(innings),
  }))
}

function matchResult(match) {
  return match.resultSummary || (match.winnerTeam?.teamName ? `${match.winnerTeam.teamName} won` : '')
}

export function MatchCard({ match, scorecard, scorecardError }) {
  const status = match.status || 'SCHEDULED'
  const statusVariant = status === 'LIVE' ? 'live' : status === 'COMPLETED' ? 'success' : status === 'ABANDONED' ? 'warning' : 'neutral'
  const scores = inningsSummary(scorecard)

  return (
    <Link className="match-card-link" to={`/matches/${match.id}`}>
      <Card className={`match-card ${status === 'LIVE' ? 'match-card-live' : ''}`}>
        <div className="match-card-head">
          <div className="match-card-meta">
            <Badge variant={statusVariant}>{status === 'LIVE' && <span className="live-dot" />}{status.replace('_', ' ')}</Badge>
            <span>{match.matchType || 'Match'}</span>
            {match.totalOvers && <span>{match.totalOvers} overs</span>}
          </div>
          <ArrowUpRight size={17} className="match-card-arrow" />
        </div>

        <h3>{match.matchName || `${match.teamA?.shortName || 'Team A'} vs ${match.teamB?.shortName || 'Team B'}`}</h3>
        <div className="match-teams">
          <span>{match.teamA?.teamName || match.teamA?.shortName || 'Team A'}</span>
          <span className="match-vs">VS</span>
          <span>{match.teamB?.teamName || match.teamB?.shortName || 'Team B'}</span>
        </div>

        {scores.length > 0 ? (
          <div className="match-card-scores">
            {scores.map((item, index) => (
              <div key={`${item.team}-${index}`}>
                <span>{item.team}</span>
                <strong>{item.score || '—'}</strong>
              </div>
            ))}
          </div>
        ) : status === 'COMPLETED' ? (
          <p className="match-card-result">{matchResult(match) || 'Winner not available'}</p>
        ) : status === 'SCHEDULED' ? (
          <div className="match-card-schedule">
            <CalendarClock size={14} /><span>{formatScheduledTime(match.scheduledAt)}</span>
          </div>
        ) : (
          <p className={`match-card-result ${scorecardError ? 'has-error' : ''}`}>
            {scorecardError || matchResult(match) || (status === 'LIVE' ? 'Scorecard is not available yet.' : 'Scorecard details unavailable.')}
          </p>
        )}
        {scores.length > 0 && status === 'COMPLETED' && (
          <p className="match-card-result">{matchResult(match) || 'Winner not available'}</p>
        )}

        {match.venue && <div className="match-card-venue"><MapPin size={13} /><span>{match.venue}</span></div>}
      </Card>
    </Link>
  )
}
