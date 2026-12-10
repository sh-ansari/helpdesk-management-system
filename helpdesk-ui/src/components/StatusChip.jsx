import { Chip } from '@mui/material';
import { STATUS_CHIP_COLORS, formatLabel } from '../utils/constants';

export default function StatusChip({ status, size = 'small' }) {
  return (
    <Chip
      label={formatLabel(status)}
      color={STATUS_CHIP_COLORS[status] || 'default'}
      size={size}
      variant={status === 'CLOSED' ? 'outlined' : 'filled'}
    />
  );
}
