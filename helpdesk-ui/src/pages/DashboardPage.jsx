import { useCallback, useEffect, useState } from 'react';
import {
  Alert,
  Box,
  Button,
  Card,
  CardContent,
  CircularProgress,
  Grid2,
  LinearProgress,
  Stack,
  Table,
  TableBody,
  TableCell,
  TableContainer,
  TableHead,
  TableRow,
  Typography,
} from '@mui/material';
import AddIcon from '@mui/icons-material/Add';
import { useNavigate } from 'react-router-dom';
import { dashboardApi } from '../api/dashboardApi';
import { extractErrorMessage } from '../api/client';
import CreateTicketDialog from '../components/CreateTicketDialog';
import PriorityChip from '../components/PriorityChip';
import StatusChip from '../components/StatusChip';
import { useAuth } from '../context/AuthContext';
import { TICKET_CATEGORIES, TICKET_PRIORITIES, formatDateTime, formatLabel } from '../utils/constants';

export default function DashboardPage() {
  const { user } = useAuth();
  const navigate = useNavigate();
  const [summary, setSummary] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [createOpen, setCreateOpen] = useState(false);

  const loadSummary = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const data = await dashboardApi.getSummary();
      setSummary(data);
    } catch (err) {
      setError(extractErrorMessage(err, 'Failed to load dashboard summary'));
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    loadSummary();
  }, [loadSummary]);

  if (loading) {
    return (
      <Box sx={{ display: 'flex', justifyContent: 'center', py: 8 }}>
        <CircularProgress />
      </Box>
    );
  }

  if (error) {
    return <Alert severity="error">{error}</Alert>;
  }

  const isStaff = user?.role === 'ADMIN' || user?.role === 'SUPPORT_AGENT';
  const total = summary?.totalTickets || 0;

  const statCards = [
    { label: 'Total Tickets', value: summary.totalTickets, color: 'primary.main' },
    { label: 'Open', value: summary.openTickets, color: 'info.main' },
    { label: 'In Progress', value: summary.inProgressTickets, color: 'warning.main' },
    { label: 'Resolved', value: summary.resolvedTickets, color: 'success.main' },
    { label: 'Closed', value: summary.closedTickets, color: 'text.secondary' },
    { label: 'Unassigned Active', value: summary.unassignedTickets, color: 'error.main' },
    ...(isStaff
      ? [{ label: 'Assigned to Me', value: summary.myAssignedActiveTickets, color: 'secondary.main' }]
      : []),
  ];

  return (
    <Stack spacing={3}>
      <Box sx={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', flexWrap: 'wrap', gap: 2 }}>
        <Box>
          <Typography variant="h5">Dashboard</Typography>
          <Typography variant="body2" color="text.secondary">
            {isStaff ? 'System-wide helpdesk overview' : 'Your submitted support tickets overview'}
          </Typography>
        </Box>
        <Button variant="contained" startIcon={<AddIcon />} onClick={() => setCreateOpen(true)}>
          New Ticket
        </Button>
      </Box>

      <Grid2 container spacing={2}>
        {statCards.map((card) => (
          <Grid2 key={card.label} size={{ xs: 6, sm: 4, md: isStaff ? 3 : 2 }}>
            <Card>
              <CardContent>
                <Typography variant="caption" color="text.secondary" fontWeight={600}>
                  {card.label}
                </Typography>
                <Typography variant="h4" sx={{ mt: 0.5, color: card.color }}>
                  {card.value}
                </Typography>
              </CardContent>
            </Card>
          </Grid2>
        ))}
      </Grid2>

      <Grid2 container spacing={2}>
        <Grid2 size={{ xs: 12, md: 6 }}>
          <Card sx={{ height: '100%' }}>
            <CardContent>
              <Typography variant="h6" gutterBottom>
                Tickets by Priority
              </Typography>
              <Stack spacing={1.5} mt={2}>
                {TICKET_PRIORITIES.map((priority) => {
                  const count = summary.ticketsByPriority?.[priority] || 0;
                  const pct = total > 0 ? Math.round((count / total) * 100) : 0;
                  return (
                    <Box key={priority}>
                      <Box sx={{ display: 'flex', justifyContent: 'space-between', mb: 0.5 }}>
                        <Typography variant="body2">{formatLabel(priority)}</Typography>
                        <Typography variant="body2" fontWeight={600}>
                          {count} ({pct}%)
                        </Typography>
                      </Box>
                      <LinearProgress variant="determinate" value={pct} sx={{ height: 8, borderRadius: 4 }} />
                    </Box>
                  );
                })}
              </Stack>
            </CardContent>
          </Card>
        </Grid2>

        <Grid2 size={{ xs: 12, md: 6 }}>
          <Card sx={{ height: '100%' }}>
            <CardContent>
              <Typography variant="h6" gutterBottom>
                Tickets by Category
              </Typography>
              <Stack spacing={1.5} mt={2}>
                {TICKET_CATEGORIES.map((category) => {
                  const count = summary.ticketsByCategory?.[category] || 0;
                  const pct = total > 0 ? Math.round((count / total) * 100) : 0;
                  return (
                    <Box key={category}>
                      <Box sx={{ display: 'flex', justifyContent: 'space-between', mb: 0.5 }}>
                        <Typography variant="body2">{formatLabel(category)}</Typography>
                        <Typography variant="body2" fontWeight={600}>
                          {count} ({pct}%)
                        </Typography>
                      </Box>
                      <LinearProgress
                        variant="determinate"
                        color="secondary"
                        value={pct}
                        sx={{ height: 8, borderRadius: 4 }}
                      />
                    </Box>
                  );
                })}
              </Stack>
            </CardContent>
          </Card>
        </Grid2>
      </Grid2>

      <Card>
        <CardContent>
          <Box sx={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', mb: 2 }}>
            <Typography variant="h6">Recent Tickets</Typography>
            <Button size="small" onClick={() => navigate('/tickets')}>
              View All
            </Button>
          </Box>
          {summary.recentTickets?.length === 0 ? (
            <Typography variant="body2" color="text.secondary" py={2}>
              No tickets yet. Create your first ticket to get started.
            </Typography>
          ) : (
            <TableContainer>
              <Table size="small">
                <TableHead>
                  <TableRow>
                    <TableCell>Ticket #</TableCell>
                    <TableCell>Title</TableCell>
                    <TableCell>Status</TableCell>
                    <TableCell>Priority</TableCell>
                    <TableCell>Assignee</TableCell>
                    <TableCell>Created</TableCell>
                  </TableRow>
                </TableHead>
                <TableBody>
                  {summary.recentTickets.map((ticket) => (
                    <TableRow
                      key={ticket.id}
                      hover
                      sx={{ cursor: 'pointer' }}
                      onClick={() => navigate(`/tickets/${ticket.id}`)}
                    >
                      <TableCell sx={{ fontWeight: 600 }}>{ticket.ticketNumber}</TableCell>
                      <TableCell>{ticket.title}</TableCell>
                      <TableCell>
                        <StatusChip status={ticket.status} />
                      </TableCell>
                      <TableCell>
                        <PriorityChip priority={ticket.priority} />
                      </TableCell>
                      <TableCell>{ticket.assignedTo?.fullName || 'Unassigned'}</TableCell>
                      <TableCell>{formatDateTime(ticket.createdAt)}</TableCell>
                    </TableRow>
                  ))}
                </TableBody>
              </Table>
            </TableContainer>
          )}
        </CardContent>
      </Card>

      <CreateTicketDialog
        open={createOpen}
        onClose={() => setCreateOpen(false)}
        onCreated={() => {
          setCreateOpen(false);
          loadSummary();
        }}
      />
    </Stack>
  );
}
