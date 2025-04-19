
import React from 'react';
import { UserPlus, UserMinus } from 'lucide-react';
import { Button } from '@/components/ui/button';
import { CardHeader, CardTitle } from '@/components/ui/card';
import { ToggleGroup, ToggleGroupItem } from '@/components/ui/toggle-group';
import { ViewMode } from '@/types/instagram';
import { Copy } from 'lucide-react';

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
      <div className="flex flex-row items-center justify-between">
        <CardTitle className="text-lg sm:text-xl">
          {viewMode === 'non-followers' ? 'Non-Followers' : 'Non-Following'} ({userCount})
        </CardTitle>
        <div className="flex gap-2">
          <Button
            variant="outline"
            size="sm"
            onClick={onReset}
            className="text-sm sm:text-base flex items-center justify-center transition-opacity hover:opacity-80"
          >
            <Plus size={16} className="animate-fade-in" />
            <span className="hidden sm:inline animate-fade-in">New</span>
          </Button>
          <Button
            variant="outline"
            size="sm"
            onClick={onCopy}
            className="text-sm sm:text-base flex items-center justify-center"
          >
            <Copy size={16} />
            <span className="hidden sm:inline">Copy</span>
          </Button>
        </div>
      </div>
      
      <ToggleGroup
        type="single"
        value={viewMode}
        onValueChange={(value) => value && onViewModeChange(value as ViewMode)}
        className="justify-start"
      >
        <ToggleGroupItem value="non-followers" aria-label="Show non-followers" className="text-xs sm:text-base">
          <UserMinus className="mr-2 h-3 w-3 sm:h-4 sm:w-4" />
          <span className="whitespace-nowrap">Non-Followers</span>
        </ToggleGroupItem>
        <ToggleGroupItem value="non-following" aria-label="Show non-following" className="text-xs sm:text-base">
          <UserPlus className="mr-2 h-3 w-3 sm:h-4 sm:w-4" />
          <span className="whitespace-nowrap">Non-Following</span>
        </ToggleGroupItem>
      </ToggleGroup>
    </CardHeader>
  );
};

export default ResultsTableHeader;
