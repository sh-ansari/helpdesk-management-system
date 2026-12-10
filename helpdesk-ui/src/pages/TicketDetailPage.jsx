import { useCallback, useEffect, useState } from 'react';
import {
  Alert,
  Box,
  Button,
  Card,
  CardContent,
  Checkbox,
  Chip,
  CircularProgress,
  Dialog,
  DialogActions,
  DialogContent,
  DialogTitle,
  Divider,
  FormControlLabel,
  Grid2,
  MenuItem,
  Stack,
  TextField,
  Typography,
} from '@mui/material';
import ArrowBackIcon from '@mui/icons-material/ArrowBack';
import EditIcon from '@mui/icons-material/Edit';
import LockIcon from '@mui/icons-material/Lock';
import SendIcon from '@mui/icons-material/Send';
import { useNavigate, useParams } from 'react-router-dom';
import { commentApi } from '../api/commentApi';
import { ticketApi } from '../api/ticketApi';
import { userApi } from '../api/userApi';
import { extractErrorMessage } from '../api/client';
import PriorityChip from '../components/PriorityChip';
import StatusChip from '../components/StatusChip';
import { useAuth } from '../context/AuthContext';
import {
  TICKET_CATEGORIES,
  TICKET_PRIORITIES,
  formatDateTime,
  formatLabel,
  getAllowedTransitions,
} from '../utils/constants';

export default function TicketDetailPage() {
  const { id } = useParams();
  const navigate = useNavigate();
  const { user } = useAuth();
  const isStaff = user?.role === 'ADMIN' || user?.role === 'SUPPORT_AGENT';

  const [ticket, setTicket] = useState(null);
  const [comments, setComments] = useState([]);
  const [agents, setAgents] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [actionError, setActionError] = useState('');

  const [selectedAssignee, setSelectedAssignee] = useState('');
  const [assigning, setAssigning] = useState(false);

  const [commentBody, setCommentBody] = useState('');
  const [isInternalNote, setIsInternalNote] = useState(false);
  const [postingComment, setPostingComment] = useState(false);

  const [editOpen, setEditOpen] = useState(false);
  const [editForm, setEditForm] = useState({ title: '', description: '', priority: 'MEDIUM', category: 'SOFTWARE' });
  const [savingEdit, setSavingEdit] = useState(false);
  const [editError, setEditError] = useState('');

  const [resolveOpen, setResolveOpen] = useState(false);
  const [resolutionNotes, setResolutionNotes] = useState('');
  const [updatingStatus, setUpdatingStatus] = useState(false);
  const [resolveError, setResolveError] = useState('');

  const loadData = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const [ticketData, commentsData, agentList] = await Promise.all([
        ticketApi.getById(id),
        commentApi.list(id),
        isStaff ? userApi.listActiveAgents().catch(() => []) : Promise.resolve([]),
      ]);
      setTicket(ticketData);
      setComments(commentsData);
      setAgents(agentList);
      setSelectedAssignee(ticketData.assignedTo?.id ? String(ticketData.assignedTo.id) : '');
    } catch (err) {
      setError(extractErrorMessage(err, 'Failed to load ticket details'));
    } finally {
      setLoading(false);
    }
  }, [id, isStaff]);

  useEffect(() => {
    loadData();
  }, [loadData]);

  const handleAssign = async () => {
    if (!selectedAssignee) return;
    setActionError('');
    setAssigning(true);
    try {
      const updated = await ticketApi.assign(id, Number(selectedAssignee));
      setTicket(updated);
    } catch (err) {
      setActionError(extractErrorMessage(err, 'Failed to assign ticket'));
    } finally {
      setAssigning(false);
    }
  };

  const handleStatusTransition = async (targetStatus, notes = undefined) => {
    setActionError('');
    setResolveError('');
    setUpdatingStatus(true);
    try {
      const updated = await ticketApi.updateStatus(id, {
        status: targetStatus,
        resolutionNotes: notes,
      });
      setTicket(updated);
      setResolveOpen(false);
      setResolutionNotes('');
    } catch (err) {
      const message = extractErrorMessage(err, 'Failed to update ticket status');
      if (targetStatus === 'RESOLVED' && resolveOpen) {
        setResolveError(message);
      } else {
        setActionError(message);
      }
    } finally {
      setUpdatingStatus(false);
    }
  };

  const openEditDialog = () => {
    setEditError('');
    setEditForm({
      title: ticket.title,
      description: ticket.description,
      priority: ticket.priority,
      category: ticket.category,
    });
    setEditOpen(true);
  };

  const handleEditSubmit = async (event) => {
    event.preventDefault();
    setEditError('');
    setSavingEdit(true);
    try {
      const updated = await ticketApi.update(id, editForm);
      setTicket(updated);
      setEditOpen(false);
    } catch (err) {
      setEditError(extractErrorMessage(err, 'Failed to update ticket'));
    } finally {
      setSavingEdit(false);
    }
  };

  const handleAddComment = async (event) => {
    event.preventDefault();
    if (!commentBody.trim()) return;
    setActionError('');
    setPostingComment(true);
    try {
      const created = await commentApi.create(id, {
        body: commentBody,
        internal: isStaff ? isInternalNote : false,
      });
      setComments((prev) => [...prev, created]);
      setCommentBody('');
      setIsInternalNote(false);
    } catch (err) {
      setActionError(extractErrorMessage(err, 'Failed to post comment'));
    } finally {
      setPostingComment(false);
    }
  };

  if (loading) {
    return (
      <Box sx={{ display: 'flex', justifyContent: 'center', py: 8 }}>
        <CircularProgress />
      </Box>
    );
  }

  if (error) {
    return (
      <Stack spacing={2}>
        <Button startIcon={<ArrowBackIcon />} onClick={() => navigate('/tickets')} sx={{ alignSelf: 'flex-start' }}>
          Back to Tickets
        </Button>
        <Alert severity="error">{error}</Alert>
      </Stack>
    );
  }

  const canEdit = ticket.status !== 'CLOSED' && (isStaff || ticket.status === 'OPEN');
  const canAssign = isStaff && ticket.status !== 'RESOLVED' && ticket.status !== 'CLOSED';
  const allowedTransitions = getAllowedTransitions(ticket.status, user?.role);

  return (
    <Stack spacing={2}>
      <Box sx={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', flexWrap: 'wrap', gap: 1.5 }}>
        <Button size="small" startIcon={<ArrowBackIcon />} onClick={() => navigate('/tickets')}>
          Back to Tickets
        </Button>
        {canEdit && (
          <Button size="small" variant="outlined" startIcon={<EditIcon />} onClick={openEditDialog}>
            Edit Ticket
          </Button>
        )}
      </Box>

      {actionError && (
        <Alert severity="error" onClose={() => setActionError('')}>
          {actionError}
        </Alert>
      )}

      <Grid2 container spacing={2}>
        <Grid2 size={{ xs: 12, lg: 8 }}>
          <Stack spacing={2}>
            <Card>
              <CardContent sx={{ p: 2, '&:last-child': { pb: 2 } }}>
                <Stack direction="row" spacing={1} alignItems="center" flexWrap="wrap" mb={1} useFlexGap>
                  <Chip label={ticket.ticketNumber} size="small" color="primary" />
                  <StatusChip status={ticket.status} />
                  <PriorityChip priority={ticket.priority} />
                  <Chip label={formatLabel(ticket.category)} size="small" variant="outlined" />
                </Stack>
                <Typography variant="h6" fontWeight={700} gutterBottom>
                  {ticket.title}
                </Typography>
                <Typography variant="body2" sx={{ whiteSpace: 'pre-wrap', mt: 1, color: 'text.primary' }}>
                  {ticket.description}
                </Typography>

                {ticket.resolutionNotes && (
                  <Alert severity="success" sx={{ mt: 2 }}>
                    <Typography variant="subtitle2" fontWeight={600}>
                      Resolution Notes
                    </Typography>
                    <Typography variant="body2" sx={{ whiteSpace: 'pre-wrap' }}>
                      {ticket.resolutionNotes}
                    </Typography>
                  </Alert>
                )}
              </CardContent>
            </Card>

            <Card>
              <CardContent sx={{ p: 2, '&:last-child': { pb: 2 } }}>
                <Typography variant="subtitle1" fontWeight={600} gutterBottom>
                  Comments ({comments.length})
                </Typography>

                <Stack spacing={1.5} my={1.5}>
                  {comments.length === 0 ? (
                    <Typography variant="body2" color="text.secondary">
                      No comments yet.
                    </Typography>
                  ) : (
                    comments.map((comment) => (
                      <Box
                        key={comment.id}
                        sx={{
                          p: 1.5,
                          borderRadius: 1.5,
                          border: '1px solid',
                          borderColor: comment.internal ? 'warning.main' : 'divider',
                          bgcolor: comment.internal ? 'rgba(245, 158, 11, 0.08)' : 'background.default',
                        }}
                      >
                        <Box sx={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', mb: 0.75, gap: 1, flexWrap: 'wrap' }}>
                          <Stack direction="row" spacing={1} alignItems="center">
                            <Typography variant="subtitle2">{comment.author?.fullName}</Typography>
                            <Chip label={formatLabel(comment.author?.role)} size="small" variant="outlined" />
                            {comment.internal && (
                              <Chip
                                icon={<LockIcon />}
                                label="Internal Note"
                                size="small"
                                color="warning"
                              />
                            )}
                          </Stack>
                          <Typography variant="caption" color="text.secondary">
                            {formatDateTime(comment.createdAt)}
                          </Typography>
                        </Box>
                        <Typography variant="body2" sx={{ whiteSpace: 'pre-wrap' }}>
                          {comment.body}
                        </Typography>
                      </Box>
                    ))
                  )}
                </Stack>

                <Divider sx={{ my: 1.5 }} />

                {ticket.status === 'CLOSED' ? (
                  <Alert severity="info">Comments are disabled because this ticket is closed.</Alert>
                ) : (
                  <Box component="form" onSubmit={handleAddComment}>
                    <TextField
                      label="Add a comment"
                      size="small"
                      value={commentBody}
                      onChange={(e) => setCommentBody(e.target.value)}
                      multiline
                      rows={2}
                      fullWidth
                      required
                      inputProps={{ maxLength: 3000 }}
                    />
                    <Box sx={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', mt: 1, flexWrap: 'wrap', gap: 1 }}>
                      {isStaff ? (
                        <FormControlLabel
                          control={
                            <Checkbox
                              size="small"
                              checked={isInternalNote}
                              onChange={(e) => setIsInternalNote(e.target.checked)}
                            />
                          }
                          label={<Typography variant="body2">Internal support note (hidden from employee)</Typography>}
                        />
                      ) : (
                        <Box />
                      )}
                      <Button
                        type="submit"
                        size="small"
                        variant="contained"
                        endIcon={<SendIcon />}
                        disabled={postingComment || !commentBody.trim()}
                      >
                        {postingComment ? 'Posting...' : 'Post Comment'}
                      </Button>
                    </Box>
                  </Box>
                )}
              </CardContent>
            </Card>
          </Stack>
        </Grid2>

        <Grid2 size={{ xs: 12, lg: 4 }}>
          <Stack spacing={2}>
            <Card>
              <CardContent sx={{ p: 2, '&:last-child': { pb: 2 } }}>
                <Typography variant="subtitle1" fontWeight={600} gutterBottom>
                  Details
                </Typography>
                <Stack spacing={1.25} divider={<Divider />}>
                  <Grid2 container spacing={1.5}>
                    <Grid2 size={{ xs: 12, sm: 6, lg: 12 }}>
                      <Typography variant="caption" color="text.secondary" display="block">
                        Requester
                      </Typography>
                      <Typography variant="body2" fontWeight={600}>
                        {ticket.createdBy?.fullName}
                      </Typography>
                      <Typography variant="caption" color="text.secondary">
                        {ticket.createdBy?.email}
                      </Typography>
                    </Grid2>
                    <Grid2 size={{ xs: 12, sm: 6, lg: 12 }}>
                      <Typography variant="caption" color="text.secondary" display="block">
                        Assignee
                      </Typography>
                      <Typography variant="body2" fontWeight={600}>
                        {ticket.assignedTo?.fullName || 'Unassigned'}
                      </Typography>
                      {ticket.assignedTo?.email && (
                        <Typography variant="caption" color="text.secondary">
                          {ticket.assignedTo.email}
                        </Typography>
                      )}
                    </Grid2>
                  </Grid2>
                  <Grid2 container spacing={1.25}>
                    <Grid2 size={6}>
                      <Typography variant="caption" color="text.secondary" display="block">
                        Created
                      </Typography>
                      <Typography variant="caption">{formatDateTime(ticket.createdAt)}</Typography>
                    </Grid2>
                    <Grid2 size={6}>
                      <Typography variant="caption" color="text.secondary" display="block">
                        Updated
                      </Typography>
                      <Typography variant="caption">{formatDateTime(ticket.updatedAt)}</Typography>
                    </Grid2>
                    {ticket.resolvedAt && (
                      <Grid2 size={6}>
                        <Typography variant="caption" color="text.secondary" display="block">
                          Resolved
                        </Typography>
                        <Typography variant="caption">{formatDateTime(ticket.resolvedAt)}</Typography>
                      </Grid2>
                    )}
                    {ticket.closedAt && (
                      <Grid2 size={6}>
                        <Typography variant="caption" color="text.secondary" display="block">
                          Closed
                        </Typography>
                        <Typography variant="caption">{formatDateTime(ticket.closedAt)}</Typography>
                      </Grid2>
                    )}
                  </Grid2>
                </Stack>
              </CardContent>
            </Card>

            {canAssign && (
              <Card>
                <CardContent sx={{ p: 2, '&:last-child': { pb: 2 } }}>
                  <Typography variant="subtitle1" fontWeight={600} gutterBottom>
                    Assign Agent
                  </Typography>
                  <Stack spacing={1.5}>
                    <TextField
                      select
                      size="small"
                      label="Support Agent"
                      value={selectedAssignee}
                      onChange={(e) => setSelectedAssignee(e.target.value)}
                      fullWidth
                    >
                      {ticket.assignedTo &&
                        !agents.some((agent) => String(agent.id) === String(ticket.assignedTo.id)) && (
                          <MenuItem value={String(ticket.assignedTo.id)}>
                            {ticket.assignedTo.fullName} ({ticket.assignedTo.email})
                          </MenuItem>
                        )}
                      {agents.map((agent) => (
                        <MenuItem key={agent.id} value={String(agent.id)}>
                          {agent.fullName} ({agent.email})
                        </MenuItem>
                      ))}
                    </TextField>
                    <Button
                      size="small"
                      variant="contained"
                      onClick={handleAssign}
                      disabled={assigning || !selectedAssignee}
                      fullWidth
                    >
                      {assigning ? 'Assigning...' : 'Assign Ticket'}
                    </Button>
                  </Stack>
                </CardContent>
              </Card>
            )}

            {allowedTransitions.length > 0 && (
              <Card>
                <CardContent sx={{ p: 2, '&:last-child': { pb: 2 } }}>
                  <Typography variant="subtitle1" fontWeight={600} gutterBottom>
                    Workflow Actions
                  </Typography>
                  <Stack spacing={1}>
                    {allowedTransitions.map((targetStatus) => (
                      <Button
                        key={targetStatus}
                        size="small"
                        variant={targetStatus === 'RESOLVED' || targetStatus === 'CLOSED' ? 'contained' : 'outlined'}
                        color={targetStatus === 'RESOLVED' ? 'success' : targetStatus === 'CLOSED' ? 'inherit' : 'primary'}
                        disabled={updatingStatus}
                        onClick={() => {
                          if (targetStatus === 'RESOLVED') {
                            setResolveError('');
                            setResolveOpen(true);
                          } else {
                            handleStatusTransition(targetStatus);
                          }
                        }}
                        fullWidth
                      >
                        Mark as {formatLabel(targetStatus)}
                      </Button>
                    ))}
                  </Stack>
                </CardContent>
              </Card>
            )}
          </Stack>
        </Grid2>
      </Grid2>

      <Dialog open={editOpen} onClose={() => !savingEdit && setEditOpen(false)} fullWidth maxWidth="sm">
        <Box component="form" onSubmit={handleEditSubmit}>
          <DialogTitle>Edit Ticket</DialogTitle>
          <DialogContent sx={{ display: 'flex', flexDirection: 'column', gap: 2, pt: '12px !important' }}>
            {editError && <Alert severity="error">{editError}</Alert>}
            <TextField
              label="Title"
              value={editForm.title}
              onChange={(e) => setEditForm({ ...editForm, title: e.target.value })}
              required
              fullWidth
              inputProps={{ minLength: 5, maxLength: 200 }}
            />
            <Box sx={{ display: 'grid', gridTemplateColumns: '1fr 1fr', gap: 2 }}>
              <TextField
                select
                label="Category"
                value={editForm.category}
                onChange={(e) => setEditForm({ ...editForm, category: e.target.value })}
                required
              >
                {TICKET_CATEGORIES.map((c) => (
                  <MenuItem key={c} value={c}>
                    {formatLabel(c)}
                  </MenuItem>
                ))}
              </TextField>
              <TextField
                select
                label="Priority"
                value={editForm.priority}
                onChange={(e) => setEditForm({ ...editForm, priority: e.target.value })}
                required
              >
                {TICKET_PRIORITIES.map((p) => (
                  <MenuItem key={p} value={p}>
                    {formatLabel(p)}
                  </MenuItem>
                ))}
              </TextField>
            </Box>
            <TextField
              label="Description"
              value={editForm.description}
              onChange={(e) => setEditForm({ ...editForm, description: e.target.value })}
              required
              multiline
              rows={4}
              inputProps={{ minLength: 10, maxLength: 5000 }}
            />
          </DialogContent>
          <DialogActions sx={{ px: 3, pb: 2 }}>
            <Button onClick={() => setEditOpen(false)} disabled={savingEdit}>
              Cancel
            </Button>
            <Button type="submit" variant="contained" disabled={savingEdit}>
              {savingEdit ? 'Saving...' : 'Save Changes'}
            </Button>
          </DialogActions>
        </Box>
      </Dialog>

      <Dialog open={resolveOpen} onClose={() => !updatingStatus && setResolveOpen(false)} fullWidth maxWidth="sm">
        <DialogTitle>Resolve Ticket</DialogTitle>
        <DialogContent sx={{ display: 'flex', flexDirection: 'column', gap: 2, pt: '12px !important' }}>
          {resolveError && <Alert severity="error">{resolveError}</Alert>}
          <TextField
            label="Resolution Notes (Optional)"
            value={resolutionNotes}
            onChange={(e) => setResolutionNotes(e.target.value)}
            multiline
            rows={4}
            fullWidth
            inputProps={{ maxLength: 2000 }}
          />
        </DialogContent>
        <DialogActions sx={{ px: 3, pb: 2 }}>
          <Button onClick={() => setResolveOpen(false)} disabled={updatingStatus}>
            Cancel
          </Button>
          <Button
            variant="contained"
            color="success"
            disabled={updatingStatus}
            onClick={() => handleStatusTransition('RESOLVED', resolutionNotes)}
          >
            {updatingStatus ? 'Resolving...' : 'Confirm Resolution'}
          </Button>
        </DialogActions>
      </Dialog>
    </Stack>
  );
}
