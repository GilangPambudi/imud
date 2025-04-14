import React, { useState } from 'react';
import {
  Copy,
  Plus,
  ArrowDownAZ,
  ArrowUpAZ,
  ArrowDown01,
  ArrowUp01
} from 'lucide-react';
import { Button } from '@/components/ui/button';
import { Card, CardContent, CardHeader, CardTitle } from '@/components/ui/card';
import {
  Table,
  TableBody,
  TableCell,
  TableHead,
  TableHeader,
  TableRow
} from '@/components/ui/table';
import { SortField, SortOrder, UserData } from '@/types/instagram';
import { useToast } from '@/hooks/use-toast';

interface ResultsTableProps {
  users: UserData[];
  onReset: () => void;
}

const ResultsTable: React.FC<ResultsTableProps> = ({ users, onReset }) => {
  // Default sorting berdasarkan username secara ascending
  const [sortField, setSortField] = useState<SortField>('username');
  const [sortOrder, setSortOrder] = useState<SortOrder>('asc');
  const [searchQuery, setSearchQuery] = useState(''); // State untuk pencarian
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

  const getSortIcon = (field: SortField) => {
    if (sortField !== field) return null;

    if (field === 'username') {
      return sortOrder === 'asc' ? <ArrowDownAZ size={16} /> : <ArrowUpAZ size={16} />;
    } else {
      return sortOrder === 'asc' ? <ArrowDown01 size={16} /> : <ArrowUp01 size={16} />;
    }
  };

  return (
    <Card className="w-full">
      <CardHeader className="flex flex-row items-center justify-between pb-2 gap-2">
        <CardTitle className="text-lg sm:text-xl">Non-Followers ({sortedUsers.length})</CardTitle>
        <div className="flex gap-2">
          <Button
            variant="outline"
            size="sm"
            onClick={onReset}
            className="text-sm sm:text-base flex items-center justify-center"
          >
            <Plus size={16} />
            <span className="hidden sm:inline">New</span>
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
                    Following Since {getSortIcon('timestamp')}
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
                        {user.username}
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
    </Card>
  );
};

export default ResultsTable;