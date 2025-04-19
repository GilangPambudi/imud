
import React from 'react';
import { Loader2 } from 'lucide-react';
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
import { Progress } from '@/components/ui/progress';

interface ResetDialogProps {
  isOpen: boolean;
  onOpenChange: (open: boolean) => void;
  isResetting: boolean;
  progress: number;
  onConfirm: () => void;
}

const ResetDialog: React.FC<ResetDialogProps> = ({
  isOpen,
  onOpenChange,
  isResetting,
  progress,
  onConfirm,
}) => {
  return (
    <AlertDialog open={isOpen} onOpenChange={onOpenChange}>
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
              onConfirm();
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
  );
};

export default ResetDialog;
