import { lazy, Suspense } from 'react'
import { Navigate, Outlet, Route, Routes, useLocation } from 'react-router-dom'
import { useAuth } from './auth/AuthContext.jsx'
import { AppShell } from './components/layout/AppShell.jsx'
import { PageHeader, PageLoading } from './components/common/PageComponents.jsx'
import { EmptyState } from './components/common/PageComponents.jsx'

const AuthPage = lazy(() => import('./pages/auth/AuthPage.jsx').then((module) => ({ default: module.AuthPage })))
const DashboardPage = lazy(() => import('./pages/DashboardPage.jsx').then((module) => ({ default: module.DashboardPage })))
const MatchListPage = lazy(() => import('./pages/MatchListPage.jsx').then((module) => ({ default: module.MatchListPage })))
const MatchCentreLanding = lazy(() => import('./pages/MatchListPage.jsx').then((module) => ({ default: module.MatchCentreLanding })))
const MatchCentrePage = lazy(() => import('./pages/MatchCentrePage.jsx').then((module) => ({ default: module.MatchCentrePage })))
const TeamsPage = lazy(() => import('./pages/TeamsPage.jsx').then((module) => ({ default: module.TeamsPage })))
const TeamDetailPage = lazy(() => import('./pages/TeamsPage.jsx').then((module) => ({ default: module.TeamDetailPage })))
const PlayersPage = lazy(() => import('./pages/PlayersPage.jsx').then((module) => ({ default: module.PlayersPage })))
const MatchManagementPage = lazy(() => import('./pages/MatchManagementPage.jsx').then((module) => ({ default: module.MatchManagementPage })))
const SimulatorPage = lazy(() => import('./pages/SimulatorPage.jsx').then((module) => ({ default: module.SimulatorPage })))
const AnalyticsPage = lazy(() => import('./pages/AnalyticsPage.jsx').then((module) => ({ default: module.AnalyticsPage })))
const ComingSoonPage = lazy(() => import('./pages/ComingSoonPage.jsx').then((module) => ({ default: module.ComingSoonPage })))
const MatchToolsPage = lazy(() => import('./pages/MatchToolsPage.jsx').then((module) => ({ default: module.MatchToolsPage })))

function dashboardPath(role) {
  return role === 'ADMIN' ? '/admin' : '/fan'
}

function HomeRedirect() {
  const { status, user } = useAuth()
  if (status === 'checking') return <PageLoading label="Restoring your Krikbuzz session…" />
  return <Navigate to={status === 'authenticated' ? dashboardPath(user?.role) : '/login'} replace />
}

function GuestOnly() {
  const { status, user } = useAuth()
  if (status === 'checking') return <PageLoading label="Restoring your Krikbuzz session…" />
  if (status === 'authenticated') return <Navigate to={dashboardPath(user?.role)} replace />
  return <Outlet />
}

function RequireAuth() {
  const { status } = useAuth()
  const location = useLocation()
  if (status === 'checking') return <PageLoading label="Verifying your account…" />
  if (status !== 'authenticated') return <Navigate to="/login" replace state={{ from: location }} />
  return <Outlet />
}

function RoleOnly({ roles, children }) {
  const { user } = useAuth()
  if (!roles.includes(user?.role)) return <Navigate to={dashboardPath(user?.role)} replace />
  return children
}

function pageTitle(pathname) {
  const fixedPages = {
    '/fan': 'Home',
    '/admin': 'Admin Overview',
    '/matches/live': 'Live Matches',
    '/matches/upcoming': 'Upcoming Matches',
    '/matches/completed': 'Completed Matches',
    '/match-centre': 'Match Centre',
    '/teams': 'Teams',
    '/players': 'Players',
    '/admin/matches': 'Match Management',
    '/admin/teams': 'Team Management',
    '/admin/players': 'Player Management',
    '/admin/simulator': 'Simulator Control',
    '/analytics': 'Match Analytics',
    '/predictions': 'Predictions',
    '/leaderboard': 'Leaderboard',
    '/assistant': 'Ask the Match',
    '/chat': 'Match Chat',
    '/commentary': 'Commentary',
  }
  if (fixedPages[pathname]) return fixedPages[pathname]
  if (pathname.startsWith('/matches/')) return 'Match Centre'
  if (pathname.startsWith('/teams/')) return 'Teams'
  if (pathname.startsWith('/coming-soon/')) return 'Coming Soon'
  return 'Krikbuzz Live'
}

function AuthenticatedLayout() {
  const { user, logout } = useAuth()
  const { pathname } = useLocation()
  return (
    <AppShell
      user={user}
      onLogout={logout}
      isAuthenticated
      activePage={pageTitle(pathname)}
    >
      <Outlet />
    </AppShell>
  )
}

function NotFoundPage() {
  return (
    <>
      <PageHeader eyebrow="404" title="Page not found" description="This destination is not part of the current Krikbuzz Live experience." />
      <EmptyState title="That page isn’t here" description="Choose a destination from the navigation to continue." />
    </>
  )
}

function App() {
  return (
    <Suspense fallback={<PageLoading label="Loading Krikbuzz Live…" />}>
      <Routes>
        <Route element={<GuestOnly />}>
          <Route path="/login" element={<AuthPage mode="login" />} />
          <Route path="/register" element={<AuthPage mode="register" />} />
        </Route>
        <Route path="/" element={<HomeRedirect />} />
        <Route element={<RequireAuth />}>
          <Route element={<AuthenticatedLayout />}>
            <Route path="/fan" element={<RoleOnly roles={['FAN']}><DashboardPage /></RoleOnly>} />
            <Route path="/admin" element={<RoleOnly roles={['ADMIN']}><DashboardPage /></RoleOnly>} />
            <Route path="/matches/live" element={<MatchListPage kind="live" />} />
            <Route path="/matches/upcoming" element={<MatchListPage kind="upcoming" />} />
            <Route path="/matches/completed" element={<MatchListPage kind="completed" />} />
            <Route path="/match-centre" element={<MatchCentreLanding />} />
            <Route path="/matches/:matchId" element={<MatchCentrePage />} />
            <Route path="/teams" element={<TeamsPage />} />
            <Route path="/teams/:teamId" element={<TeamDetailPage />} />
            <Route path="/players" element={<PlayersPage />} />
            <Route path="/analytics" element={<AnalyticsPage />} />
            <Route path="/predictions" element={<MatchToolsPage mode="predictions" />} />
            <Route path="/leaderboard" element={<MatchToolsPage mode="leaderboard" />} />
            <Route path="/assistant" element={<MatchToolsPage mode="assistant" />} />
            <Route path="/chat" element={<MatchToolsPage mode="chat" />} />
            <Route path="/commentary" element={<MatchToolsPage mode="commentary" />} />
            <Route path="/admin/matches" element={<RoleOnly roles={['ADMIN']}><MatchManagementPage /></RoleOnly>} />
            <Route path="/admin/teams" element={<RoleOnly roles={['ADMIN']}><TeamsPage manage /></RoleOnly>} />
            <Route path="/admin/players" element={<RoleOnly roles={['ADMIN']}><PlayersPage manage /></RoleOnly>} />
            <Route path="/admin/simulator" element={<RoleOnly roles={['ADMIN']}><SimulatorPage /></RoleOnly>} />
            <Route path="/coming-soon/:feature" element={<ComingSoonPage />} />
            <Route path="*" element={<NotFoundPage />} />
          </Route>
        </Route>
        <Route path="*" element={<HomeRedirect />} />
      </Routes>
    </Suspense>
  )
}

export default App
