import { useCallback, useEffect, useState } from 'react';
import {
  Alert,
  Box,
  Button,
  Card,
  CardContent,
  Chip,
  CircularProgress,
  Dialog,
  DialogActions,
  DialogContent,
  DialogTitle,
  IconButton,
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
  TextField,
  Tooltip,
  Typography,
} from '@mui/material';
import AddIcon from '@mui/icons-material/Add';
import EditIcon from '@mui/icons-material/Edit';
import SearchIcon from '@mui/icons-material/Search';
import { userApi } from '../api/userApi';
import { extractErrorMessage } from '../api/client';
import { useAuth } from '../context/AuthContext';
import { ROLES, ROLE_LABELS, formatDateTime } from '../utils/constants';

const INITIAL_CREATE = {
  fullName: '',
  email: '',
  password: '',
  role: 'EMPLOYEE',
  department: '',
};

export default function UsersPage() {
  const { user: currentUser } = useAuth();
  const [usersPage, setUsersPage] = useState({ content: [], totalElements: 0 });
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [actionError, setActionError] = useState('');

  const [searchInput, setSearchInput] = useState('');
  const [filters, setFilters] = useState({
    role: '',
    active: '',
    search: '',
    page: 0,
    size: 10,
  });

  const [createOpen, setCreateOpen] = useState(false);
  const [createForm, setCreateForm] = useState(INITIAL_CREATE);
  const [savingCreate, setSavingCreate] = useState(false);
  const [createError, setCreateError] = useState('');

  const [editingUser, setEditingUser] = useState(null);
  const [editForm, setEditForm] = useState({ fullName: '', role: 'EMPLOYEE', department: '' });
  const [savingEdit, setSavingEdit] = useState(false);
  const [editError, setEditError] = useState('');

  useEffect(() => {
    const timer = setTimeout(() => {
      setFilters((prev) => (prev.search === searchInput ? prev : { ...prev, search: searchInput, page: 0 }));
    }, 300);
    return () => clearTimeout(timer);
  }, [searchInput]);

  const loadUsers = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const data = await userApi.list({
        role: filters.role,
        active: filters.active === '' ? undefined : filters.active === 'true',
        search: filters.search,
        page: filters.page,
        size: filters.size,
      });
      setUsersPage(data);
    } catch (err) {
      setError(extractErrorMessage(err, 'Failed to load users'));
    } finally {
      setLoading(false);
    }
  }, [filters]);

  useEffect(() => {
    loadUsers();
  }, [loadUsers]);

  const handleCreateUser = async (event) => {
    event.preventDefault();
    setCreateError('');
    setSavingCreate(true);
    try {
      await userApi.create(createForm);
      setCreateOpen(false);
      setCreateForm(INITIAL_CREATE);
      loadUsers();
    } catch (err) {
      setCreateError(extractErrorMessage(err, 'Failed to create user'));
    } finally {
      setSavingCreate(false);
    }
  };

  const openEditDialog = (targetUser) => {
    setEditError('');
    setEditingUser(targetUser);
    setEditForm({
      fullName: targetUser.fullName,
      role: targetUser.role,
      department: targetUser.department || '',
    });
  };

  const handleUpdateUser = async (event) => {
    event.preventDefault();
    setEditError('');
    setSavingEdit(true);
    try {
      await userApi.update(editingUser.id, editForm);
      setEditingUser(null);
      loadUsers();
    } catch (err) {
      setEditError(extractErrorMessage(err, 'Failed to update user'));
    } finally {
      setSavingEdit(false);
    }
  };

  const handleToggleStatus = async (targetUser) => {
    setActionError('');
    try {
      await userApi.updateStatus(targetUser.id, !targetUser.active);
      loadUsers();
    } catch (err) {
      setActionError(extractErrorMessage(err, 'Failed to update user status'));
    }
  };

  return (
    <Stack spacing={2}>
      <Box sx={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', flexWrap: 'wrap', gap: 1.5 }}>
        <Box>
          <Typography variant="h5">User Management</Typography>
          <Typography variant="body2" color="text.secondary">
            Manage employee, support agent, and admin accounts
          </Typography>
        </Box>
        <Button
          variant="contained"
          size="small"
          startIcon={<AddIcon />}
          onClick={() => {
            setCreateError('');
            setCreateOpen(true);
          }}
        >
          Add User
        </Button>
      </Box>

      {actionError && (
        <Alert severity="error" onClose={() => setActionError('')}>
          {actionError}
        </Alert>
      )}

      <Card>
        <CardContent sx={{ p: 1.75, '&:last-child': { pb: 1.75 } }}>
          <Stack direction={{ xs: 'column', sm: 'row' }} spacing={1.5}>
            <TextField
              size="small"
              placeholder="Search name, email, department..."
              value={searchInput}
              onChange={(e) => setSearchInput(e.target.value)}
              sx={{ flexGrow: 1 }}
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
              label="Role"
              value={filters.role}
              onChange={(e) => setFilters({ ...filters, role: e.target.value, page: 0 })}
              sx={{ minWidth: 160 }}
            >
              <MenuItem value="">All Roles</MenuItem>
              {ROLES.map((role) => (
                <MenuItem key={role} value={role}>
                  {ROLE_LABELS[role]}
                </MenuItem>
              ))}
            </TextField>
            <TextField
              select
              size="small"
              label="Status"
              value={filters.active}
              onChange={(e) => setFilters({ ...filters, active: e.target.value, page: 0 })}
              sx={{ minWidth: 140 }}
            >
              <MenuItem value="">All</MenuItem>
              <MenuItem value="true">Active</MenuItem>
              <MenuItem value="false">Inactive</MenuItem>
            </TextField>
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
              <Table size="small">
                <TableHead>
                  <TableRow>
                    <TableCell>Name</TableCell>
                    <TableCell>Email</TableCell>
                    <TableCell>Role</TableCell>
                    <TableCell>Department</TableCell>
                    <TableCell>Status</TableCell>
                    <TableCell>Created</TableCell>
                    <TableCell align="right">Actions</TableCell>
                  </TableRow>
                </TableHead>
                <TableBody>
                  {usersPage.content.length === 0 ? (
                    <TableRow>
                      <TableCell colSpan={7} align="center" sx={{ py: 4 }}>
                        <Typography variant="body2" color="text.secondary">
                          No users match the selected filters.
                        </Typography>
                      </TableCell>
                    </TableRow>
                  ) : (
                    usersPage.content.map((u) => {
                      const isSelf = u.id === currentUser?.id;
                      return (
                        <TableRow key={u.id} hover>
                          <TableCell sx={{ fontWeight: 600, whiteSpace: 'nowrap' }}>{u.fullName}</TableCell>
                          <TableCell sx={{ whiteSpace: 'nowrap' }}>{u.email}</TableCell>
                          <TableCell sx={{ whiteSpace: 'nowrap' }}>
                            <Chip label={ROLE_LABELS[u.role] || u.role} size="small" variant="outlined" />
                          </TableCell>
                          <TableCell sx={{ whiteSpace: 'nowrap' }}>{u.department || '—'}</TableCell>
                          <TableCell sx={{ whiteSpace: 'nowrap' }}>
                            <Chip
                              label={u.active ? 'Active' : 'Inactive'}
                              color={u.active ? 'success' : 'default'}
                              size="small"
                            />
                          </TableCell>
                          <TableCell sx={{ whiteSpace: 'nowrap' }}>{formatDateTime(u.createdAt)}</TableCell>
                          <TableCell align="right" sx={{ whiteSpace: 'nowrap' }}>
                            <Stack direction="row" spacing={1} justifyContent="flex-end">
                              <Tooltip title="Edit user">
                                <IconButton size="small" onClick={() => openEditDialog(u)}>
                                  <EditIcon fontSize="small" />
                                </IconButton>
                              </Tooltip>
                              <Button
                                size="small"
                                color={u.active ? 'warning' : 'success'}
                                disabled={isSelf}
                                onClick={() => handleToggleStatus(u)}
                              >
                                {u.active ? 'Deactivate' : 'Activate'}
                              </Button>
                            </Stack>
                          </TableCell>
                        </TableRow>
                      );
                    })
                  )}
                </TableBody>
              </Table>
            </TableContainer>
            <TablePagination
              component="div"
              count={usersPage.totalElements || 0}
              page={filters.page}
              onPageChange={(_, newPage) => setFilters({ ...filters, page: newPage })}
              rowsPerPage={filters.size}
              onRowsPerPageChange={(e) =>
                setFilters({ ...filters, size: parseInt(e.target.value, 10), page: 0 })
              }
              rowsPerPageOptions={[5, 10, 25]}
            />
          </>
        )}
      </Card>

      <Dialog open={createOpen} onClose={() => !savingCreate && setCreateOpen(false)} fullWidth maxWidth="sm">
        <Box component="form" onSubmit={handleCreateUser}>
          <DialogTitle>Add New User</DialogTitle>
          <DialogContent sx={{ display: 'flex', flexDirection: 'column', gap: 2, pt: '12px !important' }}>
            {createError && <Alert severity="error">{createError}</Alert>}
            <TextField
              label="Full Name"
              value={createForm.fullName}
              onChange={(e) => setCreateForm({ ...createForm, fullName: e.target.value })}
              required
              inputProps={{ minLength: 2, maxLength: 100 }}
            />
            <TextField
              label="Email"
              type="email"
              value={createForm.email}
              onChange={(e) => setCreateForm({ ...createForm, email: e.target.value })}
              required
            />
            <TextField
              label="Password"
              type="password"
              value={createForm.password}
              onChange={(e) => setCreateForm({ ...createForm, password: e.target.value })}
              required
              inputProps={{ minLength: 8, maxLength: 72 }}
            />
            <Box sx={{ display: 'grid', gridTemplateColumns: '1fr 1fr', gap: 2 }}>
              <TextField
                select
                label="Role"
                value={createForm.role}
                onChange={(e) => setCreateForm({ ...createForm, role: e.target.value })}
                required
              >
                {ROLES.map((role) => (
                  <MenuItem key={role} value={role}>
                    {ROLE_LABELS[role]}
                  </MenuItem>
                ))}
              </TextField>
              <TextField
                label="Department"
                value={createForm.department}
                onChange={(e) => setCreateForm({ ...createForm, department: e.target.value })}
                inputProps={{ maxLength: 100 }}
              />
            </Box>
          </DialogContent>
          <DialogActions sx={{ px: 3, pb: 2 }}>
            <Button onClick={() => setCreateOpen(false)} disabled={savingCreate}>
              Cancel
            </Button>
            <Button type="submit" variant="contained" disabled={savingCreate}>
              {savingCreate ? 'Creating...' : 'Create User'}
            </Button>
          </DialogActions>
        </Box>
      </Dialog>

      <Dialog open={Boolean(editingUser)} onClose={() => !savingEdit && setEditingUser(null)} fullWidth maxWidth="sm">
        <Box component="form" onSubmit={handleUpdateUser}>
          <DialogTitle>Edit User ({editingUser?.email})</DialogTitle>
          <DialogContent sx={{ display: 'flex', flexDirection: 'column', gap: 2, pt: '12px !important' }}>
            {editError && <Alert severity="error">{editError}</Alert>}
            <TextField
              label="Full Name"
              value={editForm.fullName}
              onChange={(e) => setEditForm({ ...editForm, fullName: e.target.value })}
              required
              inputProps={{ minLength: 2, maxLength: 100 }}
            />
            <Box sx={{ display: 'grid', gridTemplateColumns: '1fr 1fr', gap: 2 }}>
              <TextField
                select
                label="Role"
                value={editForm.role}
                onChange={(e) => setEditForm({ ...editForm, role: e.target.value })}
                required
              >
                {ROLES.map((role) => (
                  <MenuItem key={role} value={role}>
                    {ROLE_LABELS[role]}
                  </MenuItem>
                ))}
              </TextField>
              <TextField
                label="Department"
                value={editForm.department}
                onChange={(e) => setEditForm({ ...editForm, department: e.target.value })}
                inputProps={{ maxLength: 100 }}
              />
            </Box>
          </DialogContent>
          <DialogActions sx={{ px: 3, pb: 2 }}>
            <Button onClick={() => setEditingUser(null)} disabled={savingEdit}>
              Cancel
            </Button>
            <Button type="submit" variant="contained" disabled={savingEdit}>
              {savingEdit ? 'Saving...' : 'Save Changes'}
            </Button>
          </DialogActions>
        </Box>
      </Dialog>
    </Stack>
  );
}
