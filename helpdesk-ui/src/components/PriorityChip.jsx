import { Chip } from '@mui/material';
import { PRIORITY_CHIP_COLORS, formatLabel } from '../utils/constants';

export default function PriorityChip({ priority, size = 'small' }) {
  return (
    <Chip
      label={formatLabel(priority)}
      color={PRIORITY_CHIP_COLORS[priority] || 'default'}
      size={size}
      variant="outlined"
    />
  );
}
