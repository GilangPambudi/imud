
import React, { useState } from 'react';
import { 
  Copy, 
  RefreshCw, 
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
  const [sortField, setSortField] = useState<SortField>('timestamp');
  const [sortOrder, setSortOrder] = useState<SortOrder>('desc');
  const { toast } = useToast();

  const handleSort = (field: SortField) => {
    if (sortField === field) {
      setSortOrder(sortOrder === 'asc' ? 'desc' : 'asc');
    } else {
      setSortField(field);
      setSortOrder('asc');
    }
  };

  const sortedUsers = [...users].sort((a, b) => {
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
    const text = sortedUsers
      .map(user => `${user.username}\t${user.href}\t${user.formattedDate}`)
      .join('\n');
    
    navigator.clipboard.writeText(text).then(
      () => {
        toast({
          title: "Copied to clipboard",
          description: `Copied ${sortedUsers.length} users to clipboard`,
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
      <CardHeader className="flex flex-row items-center justify-between pb-2">
        <CardTitle>Non-Followers ({sortedUsers.length})</CardTitle>
        <div className="flex gap-2">
          <Button variant="outline" size="sm" onClick={onReset}>
            <RefreshCw size={16} className="mr-1" /> New
          </Button>
          <Button variant="outline" size="sm" onClick={copyToClipboard}>
            <Copy size={16} className="mr-1" /> Copy
          </Button>
        </div>
      </CardHeader>
      <CardContent className="p-0">
        <div className="overflow-x-auto">
          <Table>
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
                <TableHead>Profile Link</TableHead>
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
                  <TableCell colSpan={3} className="text-center py-10 text-muted-foreground">
                    No results found
                  </TableCell>
                </TableRow>
              ) : (
                sortedUsers.map((user) => (
                  <TableRow key={user.username}>
                    <TableCell className="font-medium">{user.username}</TableCell>
                    <TableCell className="text-blue-600 hover:underline">
                      <a
                        href={user.href}
                        target="_blank"
                        rel="noopener noreferrer"
                      >
                        {user.href.replace('https://www.instagram.com/', '@')}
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
