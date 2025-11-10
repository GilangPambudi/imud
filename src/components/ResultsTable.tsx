
import React, { useState } from 'react';
import {
  Copy,
  Plus,
  ArrowDownAZ,
  ArrowUpAZ,
  ArrowDown01,
  ArrowUp01,
  UserPlus,
  UserMinus,
  Loader2
} from 'lucide-react';
import { Button } from '@/components/ui/button';
import { Card, CardContent, CardHeader, CardTitle, CardFooter } from '@/components/ui/card';
import { ToggleGroup, ToggleGroupItem } from '@/components/ui/toggle-group';
import {
  Table,
  TableBody,
  TableCell,
  TableHead,
  TableHeader,
  TableRow
} from '@/components/ui/table';
import {
  AlertDialog,
  AlertDialogAction,
  AlertDialogCancel,
  AlertDialogContent,
  AlertDialogDescription,
  AlertDialogFooter,
  AlertDialogHeader,
  AlertDialogTitle,
} from "@/components/ui/alert-dialog";
import { SortField, SortOrder, UserData, ViewMode } from '@/types/instagram';
import { useToast } from '@/hooks/use-toast';
import { Progress } from '@/components/ui/progress';

interface ResultsTableProps {
  users: UserData[];
  viewMode: ViewMode;
  onViewModeChange: (mode: ViewMode) => void;
  onReset: () => void;
}

const ResultsTable: React.FC<ResultsTableProps> = ({ 
  users, 
  viewMode, 
  onViewModeChange, 
  onReset 
}) => {
  const [sortField, setSortField] = useState<SortField>('username');
  const [sortOrder, setSortOrder] = useState<SortOrder>('asc');
  const [searchQuery, setSearchQuery] = useState('');
  const [isModalOpen, setIsModalOpen] = useState(false);
  const [isResetting, setIsResetting] = useState(false);
  const [progress, setProgress] = useState(0);
  const { toast } = useToast();

  const handleSort = (field: SortField) => {
    if (sortField === field) {
      setSortOrder(sortOrder === 'asc' ? 'desc' : 'asc');
    } else {
      setSortField(field);
      setSortOrder('asc');
    }
  };

  const filteredUsers = users.filter((user) =>
    user.username.toLowerCase().includes(searchQuery.toLowerCase())
  );

  const sortedUsers = [...filteredUsers].sort((a, b) => {
    if (sortField === 'username') {
      return sortOrder === 'asc'
        ? a.username.localeCompare(b.username)
        : b.username.localeCompare(a.username);
    } else {
      return sortOrder === 'asc'
        ? a.timestamp - b.timestamp
        : b.timestamp - a.timestamp;
    }
  });

  const copyToClipboard = () => {
    const text = sortedUsers.map(user => user.username).join('\n');

    navigator.clipboard.writeText(text).then(
      () => {
        toast({
          title: "Copied to clipboard",
          description: `Copied ${sortedUsers.length} usernames to clipboard`,
        });
      },
      (err) => {
        console.error('Could not copy text: ', err);
        toast({
          title: "Failed to copy",
          description: "An error occurred while copying to clipboard",
          variant: "destructive",
        });
      }
    );
  };

  const handleReset = () => {
    setIsModalOpen(true);
  };

  const confirmReset = async () => {
    setIsResetting(true);
    setProgress(0);
    
    // Simulate progress with animation
    const interval = setInterval(() => {
      setProgress(prev => {
        const newProgress = prev + 10;
        if (newProgress >= 100) {
          clearInterval(interval);
          return 100;
        }
        return newProgress;
      });
    }, 100);
    
    // Wait for animation to complete
    await new Promise(resolve => setTimeout(resolve, 1200));
    
    setIsModalOpen(false);
    onReset();
    setIsResetting(false);
  };

  const getSortIcon = (field: SortField) => {
    if (sortField !== field) return null;

    if (field === 'username') {
      return sortOrder === 'asc' ? <ArrowDownAZ size={16} /> : <ArrowUpAZ size={16} />;
    } else {
      return sortOrder === 'asc' ? <ArrowDown01 size={16} /> : <ArrowUp01 size={16} />;
    }
  };

  return (
    <>
      <Card className="w-full">
        <CardHeader className="flex flex-col gap-4 pb-2">
          <div className="flex flex-row items-center justify-between">
            <CardTitle className="text-lg sm:text-xl">
              {viewMode === 'non-followers' ? 'Non-Followers' : 'Non-Following'} ({sortedUsers.length})
            </CardTitle>
            <div className="flex gap-2">
              <Button
                variant="outline"
                size="sm"
                onClick={handleReset}
                className="text-sm sm:text-base flex items-center justify-center transition-opacity hover:opacity-80"
              >
                <Plus size={16} className="animate-fade-in" />
                <span className="hidden sm:inline animate-fade-in">New</span>
              </Button>
              <Button
                variant="outline"
                size="sm"
                onClick={copyToClipboard}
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
            className="md:justify-start sm:justify-center"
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

        <CardContent className="p-0">
          <div className="p-4">
            <input
              type="text"
              placeholder="Search username..."
              value={searchQuery}
              onChange={(e) => setSearchQuery(e.target.value)}
              className="w-full px-3 py-2 border rounded-md text-sm"
            />
          </div>
          <div className="overflow-x-auto">
            <Table className="text-sm sm:text-base">
              <TableHeader>
                <TableRow>
                  <TableHead
                    className="cursor-pointer"
                    onClick={() => handleSort('username')}
                  >
                    <div className="flex items-center">
                      Username {getSortIcon('username')}
                    </div>
                  </TableHead>
                  <TableHead
                    className="cursor-pointer"
                    onClick={() => handleSort('timestamp')}
                  >
                    <div className="flex items-center">
                      {viewMode === 'non-followers' ? 'Following Since' : 'Follower Since'} {getSortIcon('timestamp')}
                    </div>
                  </TableHead>
                </TableRow>
              </TableHeader>
              <TableBody>
                {sortedUsers.length === 0 ? (
                  <TableRow>
                    <TableCell colSpan={2} className="text-center py-10 text-muted-foreground">
                      No results found
                    </TableCell>
                  </TableRow>
                ) : (
                  sortedUsers.map((user) => (
                    <TableRow key={user.username}>
                      <TableCell className="font-medium text-blue-600 hover:underline">
                        <a
                          href={user.href}
                          target="_blank"
                          rel="noopener noreferrer"
                        >
                          @{user.username}
                        </a>
                      </TableCell>
                      <TableCell>{user.formattedDate}</TableCell>
                    </TableRow>
                  ))
                )}
              </TableBody>
            </Table>
          </div>
        </CardContent>
        <CardFooter className="flex flex-col gap-4 pt-2">
          <div className="flex flex-row items-center justify-between">
            <div className="flex gap-2">
              <Button
                variant="outline"
                size="sm"
                onClick={handleReset}
                className="text-sm sm:text-base flex items-center justify-center transition-opacity hover:opacity-80"
              >
                <Plus size={16} className="animate-fade-in" />
                <span className="hidden sm:inline animate-fade-in">New</span>
              </Button>
              <Button
                variant="outline"
                size="sm"
                onClick={copyToClipboard}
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
            className="md:justify-start sm:justify-center"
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
        </CardFooter>
      </Card>
      

      <AlertDialog open={isModalOpen} onOpenChange={setIsModalOpen}>
        <AlertDialogContent className="sm:max-w-[425px] gap-4">
          <AlertDialogHeader>
            <AlertDialogTitle>Confirm Reset</AlertDialogTitle>
            <AlertDialogDescription>
              Are you sure you want to reset?
            </AlertDialogDescription>
          </AlertDialogHeader>
          
          {isResetting && (
            <div className="py-2">
              <div className="flex items-center justify-between mb-2">
                <span className="text-sm font-medium">Processing...</span>
                <span className="text-sm font-medium">{progress}%</span>
              </div>
              <Progress value={progress} className="h-2 transition-all duration-300" />
            </div>
          )}
          
          <AlertDialogFooter>
            <AlertDialogCancel disabled={isResetting}>Cancel</AlertDialogCancel>
            <AlertDialogAction
              onClick={(e) => {
                e.preventDefault();
                confirmReset();
              }}
              disabled={isResetting}
              className="gap-2"
            >
              {isResetting ? (
                <>
                  <Loader2 className="h-4 w-4 animate-spin" />
                  <span>Resetting...</span>
                </>
              ) : (
                'Confirm'
              )}
            </AlertDialogAction>
          </AlertDialogFooter>
        </AlertDialogContent>
      </AlertDialog>
    </>
  );
};

export default ResultsTable;
