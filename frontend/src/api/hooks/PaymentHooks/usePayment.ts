import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query"
import { paymentService } from "../../services/paymentService"
import { useAuthStore } from "../../../store/useAuthStore"

export const useFetchFees = () => {
    const isAuthenticated = useAuthStore((s) => s.isAuthenticated);
    const userEmail = useAuthStore((s) => s.user?.email);

    return useQuery({
        queryFn: () => paymentService.fetchFees(),
        queryKey: ["user-late-fees", userEmail],
        enabled: isAuthenticated,
        staleTime: 0,
        refetchOnMount: "always",
    });
};

export const useCreatePaymentIntent = () => {
    return useMutation({
        mutationFn: () => paymentService.createPaymentIntent()
    });
};

export const useStripePaymentComplete = () => {
    const queryClient = useQueryClient();
    return useMutation({
        mutationFn: () => paymentService.stripePaymentComplete(),
        onSuccess: () => {
            queryClient.invalidateQueries({ queryKey: ["user-late-fees"] });
        }
    });
};

export const useGetOutstandingPayments = (page: number, size: number) => {
    return useQuery({
        queryFn: () => paymentService.getOutstandingPayments(page, size),
        queryKey: ["outstanding-payments"]
    });
}

