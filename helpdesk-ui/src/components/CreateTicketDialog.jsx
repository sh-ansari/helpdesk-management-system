import { useState } from 'react';
import {
  Alert,
  Box,
  Button,
  Dialog,
  DialogActions,
  DialogContent,
  DialogTitle,
  MenuItem,
  TextField,
} from '@mui/material';
import { ticketApi } from '../api/ticketApi';
import { extractErrorMessage } from '../api/client';
import { TICKET_CATEGORIES, TICKET_PRIORITIES, formatLabel } from '../utils/constants';

const INITIAL_FORM = {
  title: '',
  description: '',
  priority: 'MEDIUM',
  category: 'SOFTWARE',
};

export default function CreateTicketDialog({ open, onClose, onCreated }) {
  const [form, setForm] = useState(INITIAL_FORM);
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState('');

  const handleClose = () => {
    if (submitting) return;
    setForm(INITIAL_FORM);
    setError('');
    onClose();
  };

  const handleSubmit = async (event) => {
    event.preventDefault();
    setError('');
    setSubmitting(true);
    try {
      const created = await ticketApi.create(form);
      setForm(INITIAL_FORM);
      onCreated(created);
    } catch (err) {
      setError(extractErrorMessage(err, 'Failed to create ticket'));
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <Dialog open={open} onClose={handleClose} fullWidth maxWidth="sm">
      <Box component="form" onSubmit={handleSubmit}>
        <DialogTitle>Create Support Ticket</DialogTitle>
        <DialogContent sx={{ display: 'flex', flexDirection: 'column', gap: 2, pt: '12px !important' }}>
          {error && <Alert severity="error">{error}</Alert>}

          <TextField
            label="Title"
            value={form.title}
            onChange={(e) => setForm({ ...form, title: e.target.value })}
            required
            fullWidth
            inputProps={{ minLength: 5, maxLength: 200 }}
            helperText="5 to 200 characters"
          />

          <Box sx={{ display: 'grid', gridTemplateColumns: { xs: '1fr', sm: '1fr 1fr' }, gap: 2 }}>
            <TextField
              select
              label="Category"
              value={form.category}
              onChange={(e) => setForm({ ...form, category: e.target.value })}
              required
              fullWidth
            >
              {TICKET_CATEGORIES.map((category) => (
                <MenuItem key={category} value={category}>
                  {formatLabel(category)}
                </MenuItem>
              ))}
            </TextField>

            <TextField
              select
              label="Priority"
              value={form.priority}
              onChange={(e) => setForm({ ...form, priority: e.target.value })}
              fullWidth
            >
              {TICKET_PRIORITIES.map((priority) => (
                <MenuItem key={priority} value={priority}>
                  {formatLabel(priority)}
                </MenuItem>
              ))}
            </TextField>
          </Box>

          <TextField
            label="Description"
            value={form.description}
            onChange={(e) => setForm({ ...form, description: e.target.value })}
            required
            multiline
            rows={4}
            fullWidth
            inputProps={{ minLength: 10, maxLength: 5000 }}
            helperText="Minimum 10 characters describing the issue"
          />
        </DialogContent>
        <DialogActions sx={{ px: 3, pb: 2 }}>
          <Button onClick={handleClose} disabled={submitting}>
            Cancel
          </Button>
          <Button type="submit" variant="contained" disabled={submitting}>
            {submitting ? 'Submitting...' : 'Submit Ticket'}
          </Button>
        </DialogActions>
      </Box>
    </Dialog>
  );
}
