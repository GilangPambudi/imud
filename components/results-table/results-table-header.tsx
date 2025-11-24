
import React from 'react';
import { UserPlus, UserMinus, Plus, Copy } from 'lucide-react';
import { Button } from '@/components/ui/button';
import { CardHeader, CardTitle } from '@/components/ui/card';
import { ToggleGroup, ToggleGroupItem } from '@/components/ui/toggle-group';
import { ViewMode } from '@/types/instagram';

interface ResultsTableHeaderProps {
  userCount: number;
  viewMode: ViewMode;
  onViewModeChange: (mode: ViewMode) => void;
  onReset: () => void;
  onCopy: () => void;
}

const ResultsTableHeader: React.FC<ResultsTableHeaderProps> = ({
  userCount,
  viewMode,
  onViewModeChange,
  onReset,
  onCopy,
}) => {
  return (
    <CardHeader className="flex flex-col gap-4 pb-2">
      {/* Mobile: Stack vertically | Desktop: Horizontal layout */}
      <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-3 w-full">
        <CardTitle className="text-lg sm:text-xl text-center sm:text-left">
          {viewMode === 'non-followers' ? 'Non-Followers' : 'Non-Following'} ({userCount})
        </CardTitle>
        <div className="flex gap-2 justify-between sm:justify-end">
          <Button
            variant="outline"
            size="sm"
            onClick={onReset}
            className="text-sm sm:text-base flex items-center justify-center transition-opacity hover:opacity-80 cursor-pointer flex-1 sm:flex-initial"
          >
            <Plus size={16} className="mr-1" />
            <span>New</span>
          </Button>
          <Button
            variant="outline"
            size="sm"
            onClick={onCopy}
            className="text-sm sm:text-base flex items-center justify-center cursor-pointer flex-1 sm:flex-initial"
          >
            <Copy size={16} className="mr-1" />
            <span>Copy</span>
          </Button>
        </div>
      </div>

      <ToggleGroup
        type="single"
        value={viewMode}
        onValueChange={(value) => value && onViewModeChange(value as ViewMode)}
        className="justify-center sm:justify-start w-full"
      >
        <ToggleGroupItem value="non-followers" aria-label="Show non-followers" className="text-xs sm:text-base cursor-pointer flex-1 sm:flex-initial">
          <UserMinus className="mr-2 h-3 w-3 sm:h-4 sm:w-4" />
          <span className="whitespace-nowrap">Non-Followers</span>
        </ToggleGroupItem>
        <ToggleGroupItem value="non-following" aria-label="Show non-following" className="text-xs sm:text-base cursor-pointer flex-1 sm:flex-initial">
          <UserPlus className="mr-2 h-3 w-3 sm:h-4 sm:w-4" />
          <span className="whitespace-nowrap">Non-Following</span>
        </ToggleGroupItem>
      </ToggleGroup>
    </CardHeader>
  );
};

export default ResultsTableHeader;
