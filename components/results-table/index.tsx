
import React, { useState } from 'react';
import { Card, CardContent } from '@/components/ui/card';
import { SortField, SortOrder, UserData, ViewMode } from '@/types/instagram';
import { toast } from "sonner";
import ResultsTableHeader from './results-table-header';
import SearchBar from './search-bar';
import UsersTable from './users-table';
import ResetDialog from './reset-dialog';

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
        toast.success("Copied to clipboard", {
          description: `Copied ${sortedUsers.length} usernames to clipboard`,
        });
      },
      (err) => {
        console.error('Could not copy text: ', err);
        toast.error("Failed to copy", {
          description: "An error occurred while copying to clipboard",
        });
      }
    );
  };

  const confirmReset = async () => {
    setIsResetting(true);
    setProgress(0);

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

    await new Promise(resolve => setTimeout(resolve, 1200));

    setIsModalOpen(false);
    onReset();
    setIsResetting(false);
  };

  return (
    <>
      <Card className="w-full border-0 shadow-none">
        <ResultsTableHeader
          userCount={sortedUsers.length}
          viewMode={viewMode}
          onViewModeChange={onViewModeChange}
          onReset={() => setIsModalOpen(true)}
          onCopy={copyToClipboard}
        />

        <CardContent className="px-4 py-0">
          <SearchBar
            searchQuery={searchQuery}
            onSearchChange={setSearchQuery}
          />
          <UsersTable
            users={sortedUsers}
            sortField={sortField}
            sortOrder={sortOrder}
            onSort={handleSort}
          />
        </CardContent>
      </Card>

      <ResetDialog
        isOpen={isModalOpen}
        onOpenChange={setIsModalOpen}
        isResetting={isResetting}
        progress={progress}
        onConfirm={confirmReset}
      />
    </>
  );
};

export default ResultsTable;
