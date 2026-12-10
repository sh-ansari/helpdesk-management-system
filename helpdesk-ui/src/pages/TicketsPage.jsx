import { useCallback, useEffect, useState } from 'react';
import {
  Alert,
  Box,
  Button,
  Card,
  CardContent,
  Checkbox,
  CircularProgress,
  FormControlLabel,
  InputAdornment,
  MenuItem,
  Stack,
  Table,
  TableBody,
  TableCell,
  TableContainer,
  TableHead,
  TablePagination,
  TableRow,
  TableSortLabel,
  TextField,
  Typography,
} from '@mui/material';
import AddIcon from '@mui/icons-material/Add';
import SearchIcon from '@mui/icons-material/Search';
import { useNavigate } from 'react-router-dom';
import { ticketApi } from '../api/ticketApi';
import { extractErrorMessage } from '../api/client';
import CreateTicketDialog from '../components/CreateTicketDialog';
import PriorityChip from '../components/PriorityChip';
import StatusChip from '../components/StatusChip';
import { useAuth } from '../context/AuthContext';
import {
  TICKET_CATEGORIES,
  TICKET_PRIORITIES,
  TICKET_STATUSES,
  formatDateTime,
  formatLabel,
} from '../utils/constants';

export default function TicketsPage() {
  const { user } = useAuth();
  const navigate = useNavigate();
  const isStaff = user?.role === 'ADMIN' || user?.role === 'SUPPORT_AGENT';

  const [ticketsPage, setTicketsPage] = useState({ content: [], totalElements: 0 });
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [createOpen, setCreateOpen] = useState(false);

  const [searchInput, setSearchInput] = useState('');
  const [filters, setFilters] = useState({
    status: '',
    priority: '',
    category: '',
    search: '',
    unassignedOnly: false,
    assignedToMe: false,
    page: 0,
    size: 10,
    sortBy: 'createdAt',
    sortDir: 'desc',
  });

  useEffect(() => {
    const timer = setTimeout(() => {
      setFilters((prev) => (prev.search === searchInput ? prev : { ...prev, search: searchInput, page: 0 }));
    }, 300);
    return () => clearTimeout(timer);
  }, [searchInput]);

  const loadTickets = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const data = await ticketApi.list({
        status: filters.status,
        priority: filters.priority,
        category: filters.category,
        search: filters.search,
        unassignedOnly: isStaff && filters.unassignedOnly ? true : undefined,
        assignedToId: isStaff && filters.assignedToMe ? user.id : undefined,
        page: filters.page,
        size: filters.size,
        sortBy: filters.sortBy,
        sortDir: filters.sortDir,
      });
      setTicketsPage(data);
    } catch (err) {
      setError(extractErrorMessage(err, 'Failed to load tickets'));
    } finally {
      setLoading(false);
    }
  }, [filters, isStaff, user?.id]);

  useEffect(() => {
    loadTickets();
  }, [loadTickets]);

  const handleSort = (column) => {
    setFilters((prev) => ({
      ...prev,
      sortBy: column,
      sortDir: prev.sortBy === column && prev.sortDir === 'asc' ? 'desc' : 'asc',
      page: 0,
    }));
  };

  const resetFilters = () => {
    setSearchInput('');
    setFilters({
      status: '',
      priority: '',
      category: '',
      search: '',
      unassignedOnly: false,
      assignedToMe: false,
      page: 0,
      size: 10,
      sortBy: 'createdAt',
      sortDir: 'desc',
    });
  };

  return (
    <Stack spacing={3}>
      <Box sx={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', flexWrap: 'wrap', gap: 2 }}>
        <Box>
          <Typography variant="h5">Tickets</Typography>
          <Typography variant="body2" color="text.secondary">
            {isStaff ? 'Manage and resolve all support requests' : 'Track and manage your support requests'}
          </Typography>
        </Box>
        <Button variant="contained" startIcon={<AddIcon />} onClick={() => setCreateOpen(true)}>
          New Ticket
        </Button>
      </Box>

      <Card>
        <CardContent>
          <Stack direction={{ xs: 'column', md: 'row' }} spacing={2} alignItems={{ md: 'center' }} flexWrap="wrap">
            <TextField
              size="small"
              placeholder="Search ticket #, title, description..."
              value={searchInput}
              onChange={(e) => setSearchInput(e.target.value)}
              sx={{ minWidth: { xs: '100%', md: 260 }, flexGrow: 1 }}
              InputProps={{
                startAdornment: (
                  <InputAdornment position="start">
                    <SearchIcon fontSize="small" />
                  </InputAdornment>
                ),
              }}
            />

            <TextField
              select
              size="small"
              label="Status"
              value={filters.status}
              onChange={(e) => setFilters({ ...filters, status: e.target.value, page: 0 })}
              sx={{ minWidth: 140 }}
            >
              <MenuItem value="">All</MenuItem>
              {TICKET_STATUSES.map((s) => (
                <MenuItem key={s} value={s}>
                  {formatLabel(s)}
                </MenuItem>
              ))}
            </TextField>

            <TextField
              select
              size="small"
              label="Priority"
              value={filters.priority}
              onChange={(e) => setFilters({ ...filters, priority: e.target.value, page: 0 })}
              sx={{ minWidth: 130 }}
            >
              <MenuItem value="">All</MenuItem>
              {TICKET_PRIORITIES.map((p) => (
                <MenuItem key={p} value={p}>
                  {formatLabel(p)}
                </MenuItem>
              ))}
            </TextField>

            <TextField
              select
              size="small"
              label="Category"
              value={filters.category}
              onChange={(e) => setFilters({ ...filters, category: e.target.value, page: 0 })}
              sx={{ minWidth: 140 }}
            >
              <MenuItem value="">All</MenuItem>
              {TICKET_CATEGORIES.map((c) => (
                <MenuItem key={c} value={c}>
                  {formatLabel(c)}
                </MenuItem>
              ))}
            </TextField>

            {isStaff && (
              <Stack direction="row" spacing={1}>
                <FormControlLabel
                  control={
                    <Checkbox
                      size="small"
                      checked={filters.unassignedOnly}
                      onChange={(e) =>
                        setFilters({
                          ...filters,
                          unassignedOnly: e.target.checked,
                          assignedToMe: e.target.checked ? false : filters.assignedToMe,
                          page: 0,
                        })
                      }
                    />
                  }
                  label="Unassigned"
                />
                <FormControlLabel
                  control={
                    <Checkbox
                      size="small"
                      checked={filters.assignedToMe}
                      onChange={(e) =>
                        setFilters({
                          ...filters,
                          assignedToMe: e.target.checked,
                          unassignedOnly: e.target.checked ? false : filters.unassignedOnly,
                          page: 0,
                        })
                      }
                    />
                  }
                  label="Mine"
                />
              </Stack>
            )}

            <Button size="small" onClick={resetFilters}>
              Reset
            </Button>
          </Stack>
        </CardContent>
      </Card>

      {error && <Alert severity="error">{error}</Alert>}

      <Card>
        {loading ? (
          <Box sx={{ display: 'flex', justifyContent: 'center', py: 6 }}>
            <CircularProgress />
          </Box>
        ) : (
          <>
            <TableContainer>
              <Table>
                <TableHead>
                  <TableRow>
                    <TableCell>
                      <TableSortLabel
                        active={filters.sortBy === 'ticketNumber'}
                        direction={filters.sortBy === 'ticketNumber' ? filters.sortDir : 'asc'}
                        onClick={() => handleSort('ticketNumber')}
                      >
                        Ticket #
                      </TableSortLabel>
                    </TableCell>
                    <TableCell>
                      <TableSortLabel
                        active={filters.sortBy === 'title'}
                        direction={filters.sortBy === 'title' ? filters.sortDir : 'asc'}
                        onClick={() => handleSort('title')}
                      >
                        Title
                      </TableSortLabel>
                    </TableCell>
                    <TableCell>
                      <TableSortLabel
                        active={filters.sortBy === 'category'}
                        direction={filters.sortBy === 'category' ? filters.sortDir : 'asc'}
                        onClick={() => handleSort('category')}
                      >
                        Category
                      </TableSortLabel>
                    </TableCell>
                    <TableCell>
                      <TableSortLabel
                        active={filters.sortBy === 'priority'}
                        direction={filters.sortBy === 'priority' ? filters.sortDir : 'asc'}
                        onClick={() => handleSort('priority')}
                      >
                        Priority
                      </TableSortLabel>
                    </TableCell>
                    <TableCell>
                      <TableSortLabel
                        active={filters.sortBy === 'status'}
                        direction={filters.sortBy === 'status' ? filters.sortDir : 'asc'}
                        onClick={() => handleSort('status')}
                      >
                        Status
                      </TableSortLabel>
                    </TableCell>
                    <TableCell>Requester</TableCell>
                    <TableCell>Assignee</TableCell>
                    <TableCell>
                      <TableSortLabel
                        active={filters.sortBy === 'createdAt'}
                        direction={filters.sortBy === 'createdAt' ? filters.sortDir : 'asc'}
                        onClick={() => handleSort('createdAt')}
                      >
                        Created
                      </TableSortLabel>
                    </TableCell>
                  </TableRow>
                </TableHead>
                <TableBody>
                  {ticketsPage.content.length === 0 ? (
                    <TableRow>
                      <TableCell colSpan={8} align="center" sx={{ py: 5 }}>
                        <Typography variant="body2" color="text.secondary">
                          No tickets match the selected filters.
                        </Typography>
                      </TableCell>
                    </TableRow>
                  ) : (
                    ticketsPage.content.map((ticket) => (
                      <TableRow
                        key={ticket.id}
                        hover
                        sx={{ cursor: 'pointer' }}
                        onClick={() => navigate(`/tickets/${ticket.id}`)}
                      >
                        <TableCell sx={{ fontWeight: 600 }}>{ticket.ticketNumber}</TableCell>
                        <TableCell>{ticket.title}</TableCell>
                        <TableCell>{formatLabel(ticket.category)}</TableCell>
                        <TableCell>
                          <PriorityChip priority={ticket.priority} />
                        </TableCell>
                        <TableCell>
                          <StatusChip status={ticket.status} />
                        </TableCell>
                        <TableCell>{ticket.createdBy?.fullName}</TableCell>
                        <TableCell>{ticket.assignedTo?.fullName || 'Unassigned'}</TableCell>
                        <TableCell>{formatDateTime(ticket.createdAt)}</TableCell>
                      </TableRow>
                    ))
                  )}
                </TableBody>
              </Table>
            </TableContainer>
            <TablePagination
              component="div"
              count={ticketsPage.totalElements || 0}
              page={filters.page}
              onPageChange={(_, newPage) => setFilters({ ...filters, page: newPage })}
              rowsPerPage={filters.size}
              onRowsPerPageChange={(e) =>
                setFilters({ ...filters, size: parseInt(e.target.value, 10), page: 0 })
              }
              rowsPerPageOptions={[5, 10, 25, 50]}
            />
          </>
        )}
      </Card>

      <CreateTicketDialog
        open={createOpen}
        onClose={() => setCreateOpen(false)}
        onCreated={(created) => {
          setCreateOpen(false);
          navigate(`/tickets/${created.id}`);
        }}
      />
    </Stack>
  );
}
