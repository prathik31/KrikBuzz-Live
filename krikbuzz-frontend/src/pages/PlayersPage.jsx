import { useCallback, useState } from 'react'
import { Pencil, Plus, RotateCcw, Trash2 } from 'lucide-react'
import { api, getApiErrorMessage } from '../api/client.js'
import { useApiResource } from '../hooks/useApiResource.js'
import { Badge, Button, Card, DataTable, Modal } from '../components/ui/index.jsx'
import { EmptyState, ErrorState, LoadingState, PageHeader } from '../components/common/PageComponents.jsx'
import { useToast } from '../components/ui/index.jsx'

const ROLES = ['BATSMAN', 'BOWLER', 'ALL_ROUNDER', 'WICKET_KEEPER']
const EMPTY_PLAYER = {
  fullName: '',
  country: '',
  role: 'BATSMAN',
  battingStyle: '',
  bowlingStyle: '',
  jerseyNumber: '',
  teamId: '',
}

export function PlayersPage({ manage = false }) {
  const notify = useToast()
  const [teamFilter, setTeamFilter] = useState('')
  const teamsRequest = useCallback(async (signal) => {
    const { data } = await api.get('/api/teams', { signal })
    return data
  }, [])
  const playersRequest = useCallback(async (signal) => {
    const endpoint = teamFilter ? `/api/teams/${teamFilter}/players` : '/api/players'
    const { data } = await api.get(endpoint, { signal })
    return data
  }, [teamFilter])
  const { data: teams, error: teamError } = useApiResource('player-team-options', teamsRequest)
  const { data: players, loading, error, refresh } = useApiResource(`players-${teamFilter}`, playersRequest)
  const [selected, setSelected] = useState(null)
  const [form, setForm] = useState(EMPTY_PLAYER)
  const [formOpen, setFormOpen] = useState(false)
  const [deleting, setDeleting] = useState(null)
  const [saving, setSaving] = useState(false)
  const [actionError, setActionError] = useState('')

  function openCreate() {
    setSelected(null)
    setForm(EMPTY_PLAYER)
    setActionError('')
    setFormOpen(true)
  }

  function openEdit(player) {
    setSelected(player)
    setForm({
      fullName: player.fullName || '',
      country: player.country || '',
      role: player.role || 'BATSMAN',
      battingStyle: player.battingStyle || '',
      bowlingStyle: player.bowlingStyle || '',
      jerseyNumber: player.jerseyNumber ?? '',
      teamId: player.teamId ?? '',
    })
    setActionError('')
    setFormOpen(true)
  }

  async function submit(event) {
    event.preventDefault()
    setSaving(true)
    setActionError('')
    const payload = {
      ...form,
      jerseyNumber: form.jerseyNumber === '' ? null : Number(form.jerseyNumber),
      teamId: Number(form.teamId),
    }
    try {
      if (selected) await api.put(`/api/players/${selected.id}`, payload)
      else await api.post('/api/players', payload)
      setFormOpen(false)
      refresh()
      notify(selected ? 'Player updated.' : 'Player created.', 'success')
    } catch (cause) {
      setActionError(getApiErrorMessage(cause, 'Unable to save this player.'))
    } finally {
      setSaving(false)
    }
  }

  async function removePlayer() {
    if (!deleting) return
    setSaving(true)
    setActionError('')
    try {
      const { data } = await api.delete(`/api/players/${deleting.id}`)
      setDeleting(null)
      refresh()
      notify(data.archived ? 'Player archived; match history is preserved.' : 'Player deleted.', 'success')
    } catch (cause) {
      setActionError(getApiErrorMessage(cause, 'Unable to delete this player.'))
    } finally {
      setSaving(false)
    }
  }

  async function restorePlayer(player) {
    try {
      await api.post(`/api/players/${player.id}/restore`)
      refresh()
      notify('Player restored.', 'success')
    } catch (cause) {
      notify(getApiErrorMessage(cause, 'Unable to restore this player.'), 'error')
    }
  }

  if (loading && !players) return <LoadingState label="Loading players…" />
  if (error && !players) return <ErrorState error={getApiErrorMessage(error)} onRetry={refresh} />

  const columns = [
    { key: 'fullName', label: 'Player', render: (player) => <>{player.fullName}{player.archived && <Badge variant="neutral">Archived</Badge>}</> },
    { key: 'role', label: 'Role', render: (player) => <Badge>{player.role.replaceAll('_', ' ')}</Badge> },
    { key: 'teamName', label: 'Team' },
    { key: 'country', label: 'Country' },
    { key: 'jerseyNumber', label: 'No.' },
    ...(manage ? [{
      key: 'actions',
      label: 'Actions',
      render: (player) => (
        <div className="table-actions">
          {player.archived
            ? <Button variant="ghost" size="small" aria-label={`Restore ${player.fullName}`} onClick={() => restorePlayer(player)}><RotateCcw size={14} /></Button>
            : <>
              <Button variant="ghost" size="small" aria-label={`Edit ${player.fullName}`} onClick={() => openEdit(player)}><Pencil size={14} /></Button>
              <Button variant="ghost" size="small" aria-label={`Remove ${player.fullName}`} onClick={() => { setDeleting(player); setActionError('') }}><Trash2 size={14} /></Button>
            </>}
        </div>
      ),
    }] : []),
  ]
  const activeTeams = (teams || []).filter((team) => !team.archived
    || (selected && String(team.id) === String(selected.teamId)))
  const visiblePlayers = manage ? players : players?.filter((player) => !player.archived)

  return (
    <>
      <PageHeader
        eyebrow={manage ? 'ADMIN WORKSPACE' : 'PLAYER DIRECTORY'}
        title={manage ? 'Player management' : 'Players'}
        description={manage ? 'Maintain player profiles and assign them to teams.' : 'Browse player profiles by team and playing role.'}
        actions={<>
          <label className="filter-control">Team
            <select value={teamFilter} onChange={(event) => setTeamFilter(event.target.value)}>
              <option value="">All teams</option>
              {(teams || []).filter((team) => !team.archived || String(team.id) === teamFilter).map((team) => <option key={team.id} value={team.id}>{team.teamName}</option>)}
            </select>
          </label>
          {manage && <Button onClick={openCreate}><Plus size={15} /> Add player</Button>}
        </>}
      />
      {teamError && <ErrorState error={getApiErrorMessage(teamError, 'Could not load team filters.')} />}
      {error && <ErrorState error={getApiErrorMessage(error)} onRetry={refresh} />}
      {visiblePlayers?.length
        ? <Card className="table-card"><DataTable columns={columns} rows={visiblePlayers} rowKey={(player) => player.id} /></Card>
        : <EmptyState title="No players found" description={teamFilter ? 'This team has no available player records.' : 'Player profiles will appear here when they are added.'} />}

      <Modal open={formOpen} title={selected ? 'Edit player' : 'Add player'} onClose={() => !saving && setFormOpen(false)}>
        <form className="management-form" onSubmit={submit}>
          <label>Full name<input required maxLength={120} value={form.fullName} onChange={(event) => setForm({ ...form, fullName: event.target.value })} /></label>
          <div className="form-grid">
            <label>Country<input required maxLength={100} value={form.country} onChange={(event) => setForm({ ...form, country: event.target.value })} /></label>
            <label>Role<select required value={form.role} onChange={(event) => setForm({ ...form, role: event.target.value })}>{ROLES.map((role) => <option key={role} value={role}>{role.replaceAll('_', ' ')}</option>)}</select></label>
          </div>
          <div className="form-grid">
            <label>Batting style<input maxLength={80} value={form.battingStyle} onChange={(event) => setForm({ ...form, battingStyle: event.target.value })} /></label>
            <label>Bowling style<input maxLength={80} value={form.bowlingStyle} onChange={(event) => setForm({ ...form, bowlingStyle: event.target.value })} /></label>
          </div>
          <div className="form-grid">
            <label>Jersey number<input type="number" min="1" value={form.jerseyNumber} onChange={(event) => setForm({ ...form, jerseyNumber: event.target.value })} /></label>
            <label>Team<select required value={form.teamId} onChange={(event) => setForm({ ...form, teamId: event.target.value })}><option value="">Select a team</option>{activeTeams.map((team) => <option key={team.id} value={team.id}>{team.teamName}</option>)}</select></label>
          </div>
          {actionError && <p className="form-error" role="alert">{actionError}</p>}
          <div className="modal-actions">
            <Button variant="secondary" type="button" disabled={saving} onClick={() => setFormOpen(false)}>Cancel</Button>
            <Button type="submit" disabled={saving || !activeTeams.length}>{saving ? 'Saving…' : selected ? 'Save changes' : 'Create player'}</Button>
          </div>
        </form>
      </Modal>

      <Modal open={Boolean(deleting)} title="Remove player" onClose={() => !saving && setDeleting(null)}>
        <div className="confirm-content">
          <p>Remove <strong>{deleting?.fullName}</strong>? Players with match history are archived so existing scorecards remain intact.</p>
          {actionError && <p className="form-error" role="alert">{actionError}</p>}
          <div className="modal-actions">
            <Button variant="secondary" disabled={saving} onClick={() => setDeleting(null)}>Cancel</Button>
            <Button variant="danger" disabled={saving} onClick={removePlayer}>{saving ? 'Removing…' : 'Remove player'}</Button>
          </div>
        </div>
      </Modal>
    </>
  )
}
