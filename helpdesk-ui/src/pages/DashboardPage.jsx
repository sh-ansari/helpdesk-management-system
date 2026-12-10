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
import {
  PRIORITY_CHIP_COLORS,
  TICKET_CATEGORIES,
  TICKET_PRIORITIES,
  formatDateTime,
  formatLabel,
} from '../utils/constants';

const PRIORITY_BAR_COLORS = {
  LOW: 'inherit',
  MEDIUM: PRIORITY_CHIP_COLORS.MEDIUM,
  HIGH: PRIORITY_CHIP_COLORS.HIGH,
  URGENT: PRIORITY_CHIP_COLORS.URGENT,
};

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
    { label: 'Total Tickets', value: summary.totalTickets, color: 'primary.main', to: '/tickets' },
    { label: 'Open', value: summary.openTickets, color: 'info.main', to: '/tickets?status=OPEN' },
    {
      label: 'In Progress',
      value: summary.inProgressTickets,
      color: 'warning.main',
      to: '/tickets?status=IN_PROGRESS',
    },
    { label: 'Resolved', value: summary.resolvedTickets, color: 'success.main', to: '/tickets?status=RESOLVED' },
    { label: 'Closed', value: summary.closedTickets, color: 'text.secondary', to: '/tickets?status=CLOSED' },
    {
      label: 'Unassigned',
      value: summary.unassignedTickets,
      color: 'error.main',
      to: isStaff ? '/tickets?unassignedOnly=true' : '/tickets',
    },
    ...(isStaff
      ? [
          {
            label: 'Assigned to Me',
            value: summary.myAssignedActiveTickets,
            color: 'secondary.main',
            to: '/tickets?assignedToMe=true',
          },
        ]
      : []),
  ];

  return (
    <Stack spacing={2}>
      <Box sx={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', flexWrap: 'wrap', gap: 1.5 }}>
        <Box>
          <Typography variant="h5">Dashboard</Typography>
          <Typography variant="body2" color="text.secondary">
            {isStaff ? 'System-wide helpdesk overview' : 'Your submitted support tickets overview'}
          </Typography>
        </Box>
        <Button variant="contained" size="small" startIcon={<AddIcon />} onClick={() => setCreateOpen(true)}>
          New Ticket
        </Button>
      </Box>

      <Grid2 container spacing={1.5}>
        {statCards.map((card) => (
          <Grid2 key={card.label} size={{ xs: 6, sm: 4, md: 3, lg: 'grow' }}>
            <Card
              onClick={() => navigate(card.to)}
              sx={{
                cursor: 'pointer',
                borderTop: '3px solid',
                borderTopColor: card.color,
                transition: 'transform 0.15s ease, background-color 0.15s ease',
                '&:hover': { bgcolor: 'action.hover', transform: 'translateY(-1px)' },
              }}
            >
              <CardContent sx={{ p: 1.5, '&:last-child': { pb: 1.5 } }}>
                <Typography variant="caption" color="text.secondary" fontWeight={600} display="block" noWrap>
                  {card.label}
                </Typography>
                <Typography variant="h5" fontWeight={700} sx={{ mt: 0.25, color: card.color }}>
                  {card.value}
                </Typography>
              </CardContent>
            </Card>
          </Grid2>
        ))}
      </Grid2>

      <Grid2 container spacing={1.5}>
        <Grid2 size={{ xs: 12, md: 6 }}>
          <Card sx={{ height: '100%' }}>
            <CardContent sx={{ p: 2, '&:last-child': { pb: 2 } }}>
              <Box sx={{ display: 'flex', justifyContent: 'space-between', alignItems: 'baseline', mb: 1.25 }}>
                <Typography variant="subtitle1" fontWeight={600}>
                  Tickets by Priority
                </Typography>
                <Typography variant="caption" color="text.secondary">
                  {total} total
                </Typography>
              </Box>
              <Grid2 container spacing={1}>
                {TICKET_PRIORITIES.map((priority) => {
                  const count = summary.ticketsByPriority?.[priority] || 0;
                  const pct = total > 0 ? Math.round((count / total) * 100) : 0;
                  return (
                    <Grid2 key={priority} size={{ xs: 12, sm: 6 }}>
                      <Box
                        onClick={() => navigate(`/tickets?priority=${priority}`)}
                        sx={{
                          p: 1,
                          borderRadius: 1.5,
                          cursor: 'pointer',
                          border: '1px solid',
                          borderColor: 'divider',
                          transition: 'background-color 0.15s ease',
                          '&:hover': { bgcolor: 'action.hover' },
                        }}
                      >
                        <Box sx={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', mb: 0.5 }}>
                          <Typography variant="caption" fontWeight={600}>
                            {formatLabel(priority)}
                          </Typography>
                          <Typography variant="caption" fontWeight={700}>
                            {count}{' '}
                            <Box component="span" sx={{ color: 'text.secondary', fontWeight: 500 }}>
                              ({pct}%)
                            </Box>
                          </Typography>
                        </Box>
                        <LinearProgress
                          variant="determinate"
                          color={PRIORITY_BAR_COLORS[priority] || 'primary'}
                          value={pct}
                          sx={{ height: 6, borderRadius: 3 }}
                        />
                      </Box>
                    </Grid2>
                  );
                })}
              </Grid2>
            </CardContent>
          </Card>
        </Grid2>

        <Grid2 size={{ xs: 12, md: 6 }}>
          <Card sx={{ height: '100%' }}>
            <CardContent sx={{ p: 2, '&:last-child': { pb: 2 } }}>
              <Box sx={{ display: 'flex', justifyContent: 'space-between', alignItems: 'baseline', mb: 1.25 }}>
                <Typography variant="subtitle1" fontWeight={600}>
                  Tickets by Category
                </Typography>
                <Typography variant="caption" color="text.secondary">
                  Click to filter
                </Typography>
              </Box>
              <Grid2 container spacing={1}>
                {TICKET_CATEGORIES.map((category) => {
                  const count = summary.ticketsByCategory?.[category] || 0;
                  const pct = total > 0 ? Math.round((count / total) * 100) : 0;
                  return (
                    <Grid2 key={category} size={{ xs: 12, sm: 6 }}>
                      <Box
                        onClick={() => navigate(`/tickets?category=${category}`)}
                        sx={{
                          p: 1,
                          borderRadius: 1.5,
                          cursor: 'pointer',
                          border: '1px solid',
                          borderColor: 'divider',
                          transition: 'background-color 0.15s ease',
                          '&:hover': { bgcolor: 'action.hover' },
                        }}
                      >
                        <Box sx={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', mb: 0.5 }}>
                          <Typography variant="caption" fontWeight={600}>
                            {formatLabel(category)}
                          </Typography>
                          <Typography variant="caption" fontWeight={700}>
                            {count}{' '}
                            <Box component="span" sx={{ color: 'text.secondary', fontWeight: 500 }}>
                              ({pct}%)
                            </Box>
                          </Typography>
                        </Box>
                        <LinearProgress
                          variant="determinate"
                          color="secondary"
                          value={pct}
                          sx={{ height: 6, borderRadius: 3 }}
                        />
                      </Box>
                    </Grid2>
                  );
                })}
              </Grid2>
            </CardContent>
          </Card>
        </Grid2>
      </Grid2>

      <Card>
        <CardContent sx={{ p: 2, '&:last-child': { pb: 1.5 } }}>
          <Box sx={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', mb: 1 }}>
            <Typography variant="subtitle1" fontWeight={600}>
              Recent Tickets
            </Typography>
            <Button size="small" onClick={() => navigate('/tickets')}>
              View All
            </Button>
          </Box>
          {summary.recentTickets?.length === 0 ? (
            <Typography variant="body2" color="text.secondary" py={1.5}>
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
                      <TableCell sx={{ fontWeight: 600, whiteSpace: 'nowrap' }}>{ticket.ticketNumber}</TableCell>
                      <TableCell sx={{ maxWidth: 320 }}>
                        <Typography variant="body2" noWrap title={ticket.title}>
                          {ticket.title}
                        </Typography>
                      </TableCell>
                      <TableCell sx={{ whiteSpace: 'nowrap' }}>
                        <StatusChip status={ticket.status} />
                      </TableCell>
                      <TableCell sx={{ whiteSpace: 'nowrap' }}>
                        <PriorityChip priority={ticket.priority} />
                      </TableCell>
                      <TableCell sx={{ whiteSpace: 'nowrap' }}>
                        {ticket.assignedTo?.fullName || 'Unassigned'}
                      </TableCell>
                      <TableCell sx={{ whiteSpace: 'nowrap' }}>{formatDateTime(ticket.createdAt)}</TableCell>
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
