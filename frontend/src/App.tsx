import { Navigate, Route, Routes } from 'react-router-dom'
import { homePathFor, useAuth } from './auth/AuthProvider'
import { LoginPage } from './auth/LoginPage'
import { RequireRole } from './auth/RequireRole'
import { Layout } from './components/Layout'
import { Spinner } from './components/ui'
import { EmployeePage } from './features/employee/EmployeePage'
import { LeadershipPage } from './features/leadership/LeadershipPage'
import { ManagerPage } from './features/manager/ManagerPage'

function Home() {
  const { status, user } = useAuth()
  if (status === 'loading') return <Spinner label="Restoring your session…" />
  return <Navigate to={user ? homePathFor(user.role) : '/login'} replace />
}

export default function App() {
  return (
    <Routes>
      <Route path="/login" element={<LoginPage />} />
      <Route element={<RequireRole><Layout /></RequireRole>}>
        <Route path="/me" element={<EmployeePage />} />
        <Route path="/team" element={<RequireRole roles={['MANAGER']}><ManagerPage /></RequireRole>} />
        <Route path="/organisation" element={<RequireRole roles={['LEADERSHIP']}><LeadershipPage /></RequireRole>} />
      </Route>
      <Route path="*" element={<Home />} />
    </Routes>
  )
}
